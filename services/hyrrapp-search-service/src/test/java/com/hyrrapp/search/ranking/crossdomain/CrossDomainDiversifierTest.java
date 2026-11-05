package com.hyrrapp.search.ranking.crossdomain;

import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CrossDomainDiversifierTest {

    private CrossDomainDiversifier diversifier;
    private SearchSortOption relevanceSort;
    private SearchSortOption dateDescSort;

    @BeforeEach
    void setUp() {
        diversifier = new CrossDomainDiversifier();
        relevanceSort = SearchSortOption.builder()
                .canonicalKey("relevance")
                .openSearchFieldPath("_score")
                .direction("DESC")
                .build();
        dateDescSort = SearchSortOption.builder()
                .canonicalKey("date_desc")
                .openSearchFieldPath("sourceUpdatedAt")
                .direction("DESC")
                .build();
    }

    @Test
    @DisplayName("Domain burst limit dampens 3+ consecutive items from the same domain by promoting an alternative domain item")
    void testDomainBurstLimit() {
        UniversalSearchHitDto j1 = UniversalSearchHitDto.builder().canonicalId("job:1").entityType("job").title("Job 1").build();
        UniversalSearchHitDto j2 = UniversalSearchHitDto.builder().canonicalId("job:2").entityType("job").title("Job 2").build();
        UniversalSearchHitDto j3 = UniversalSearchHitDto.builder().canonicalId("job:3").entityType("job").title("Job 3").build();
        UniversalSearchHitDto c1 = UniversalSearchHitDto.builder().canonicalId("company:10").entityType("company").title("Company 1").build();

        CrossDomainDiversifier.DiversificationResult result = diversifier.diversify(
                List.of(j1, j2, j3, c1),
                relevanceSort,
                2 // Multi-domain
        );

        assertThat(result.applied()).isTrue();
        assertThat(result.reorderedCount()).isGreaterThan(0);
        // c1 should be promoted ahead of j3 to satisfy MAX_CONSECUTIVE_PER_DOMAIN = 2
        assertThat(result.diversifiedHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:1", "job:2", "company:10", "job:3");
    }

    @Test
    @DisplayName("Organization repetition dampening prevents consecutive postings from the same employer")
    void testOrganizationRepetitionDampener() {
        UniversalSearchHitDto j1 = UniversalSearchHitDto.builder().canonicalId("job:1").entityType("job").subtitle("Acme Corp").title("Job 1").build();
        UniversalSearchHitDto j2 = UniversalSearchHitDto.builder().canonicalId("job:2").entityType("job").subtitle("Acme Corp").title("Job 2").build();
        UniversalSearchHitDto j3 = UniversalSearchHitDto.builder().canonicalId("job:3").entityType("job").subtitle("Zeta Tech").title("Job 3").build();

        CrossDomainDiversifier.DiversificationResult result = diversifier.diversify(
                List.of(j1, j2, j3),
                relevanceSort,
                2
        );

        assertThat(result.applied()).isTrue();
        // j3 from Zeta Tech should be placed between j1 and j2 from Acme Corp
        assertThat(result.diversifiedHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:1", "job:3", "job:2");
    }

    @Test
    @DisplayName("Single-domain query strictly skips diversification and preserves original domain ranking")
    void testSingleDomainSkipsDiversification() {
        UniversalSearchHitDto j1 = UniversalSearchHitDto.builder().canonicalId("job:1").entityType("job").subtitle("Acme").build();
        UniversalSearchHitDto j2 = UniversalSearchHitDto.builder().canonicalId("job:2").entityType("job").subtitle("Acme").build();
        UniversalSearchHitDto j3 = UniversalSearchHitDto.builder().canonicalId("job:3").entityType("job").subtitle("Acme").build();

        CrossDomainDiversifier.DiversificationResult result = diversifier.diversify(
                List.of(j1, j2, j3),
                relevanceSort,
                1 // Single domain
        );

        assertThat(result.applied()).isFalse();
        assertThat(result.skippedReason()).isEqualTo("SINGLE_DOMAIN_SEARCH");
        assertThat(result.diversifiedHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:1", "job:2", "job:3");
    }

    @Test
    @DisplayName("Explicit non-relevance sort (date_desc) strictly skips diversification to preserve user sort order")
    void testExplicitSortSkipsDiversification() {
        UniversalSearchHitDto j1 = UniversalSearchHitDto.builder().canonicalId("job:1").entityType("job").build();
        UniversalSearchHitDto j2 = UniversalSearchHitDto.builder().canonicalId("job:2").entityType("job").build();
        UniversalSearchHitDto j3 = UniversalSearchHitDto.builder().canonicalId("job:3").entityType("job").build();
        UniversalSearchHitDto c1 = UniversalSearchHitDto.builder().canonicalId("candidate:1").entityType("candidate").build();

        CrossDomainDiversifier.DiversificationResult result = diversifier.diversify(
                List.of(j1, j2, j3, c1),
                dateDescSort,
                2
        );

        assertThat(result.applied()).isFalse();
        assertThat(result.skippedReason()).isEqualTo("EXPLICIT_NON_RELEVANCE_SORT");
        assertThat(result.diversifiedHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:1", "job:2", "job:3", "candidate:1");
    }

    @Test
    @DisplayName("Diversification is deterministic and lossless across repeated executions")
    void testDeterministicAndLossless() {
        UniversalSearchHitDto j1 = UniversalSearchHitDto.builder().canonicalId("job:1").entityType("job").subtitle("A").build();
        UniversalSearchHitDto j2 = UniversalSearchHitDto.builder().canonicalId("job:2").entityType("job").subtitle("A").build();
        UniversalSearchHitDto j3 = UniversalSearchHitDto.builder().canonicalId("job:3").entityType("job").subtitle("B").build();
        UniversalSearchHitDto c1 = UniversalSearchHitDto.builder().canonicalId("company:1").entityType("company").title("C").build();

        List<UniversalSearchHitDto> input = List.of(j1, j2, j3, c1);
        CrossDomainDiversifier.DiversificationResult run1 = diversifier.diversify(input, relevanceSort, 2);
        CrossDomainDiversifier.DiversificationResult run2 = diversifier.diversify(input, relevanceSort, 2);

        assertThat(run1.diversifiedHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactlyElementsOf(run2.diversifiedHits().stream().map(UniversalSearchHitDto::getCanonicalId).toList());
        assertThat(run1.diversifiedHits()).hasSameSizeAs(input);
        assertThat(run1.diversifiedHits()).containsExactlyInAnyOrderElementsOf(input);
    }
}

