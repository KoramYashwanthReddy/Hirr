package com.hyrrapp.search.ranking.crossdomain;

import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CrossDomainDeduplicatorTest {

    private CrossDomainDeduplicator deduplicator;

    @BeforeEach
    void setUp() {
        deduplicator = new CrossDomainDeduplicator();
    }

    @Test
    @DisplayName("Deduplicates strictly by canonicalId, retaining higher ranked or higher scored duplicate")
    void testDeduplicateExactCanonicalId() {
        UniversalSearchHitDto hit1 = UniversalSearchHitDto.builder()
                .canonicalId("job:101")
                .entityType("job")
                .entityId(101L)
                .title("Software Engineer")
                .domainRank(0)
                .rawScore(10.0d)
                .build();

        UniversalSearchHitDto hit1DuplicateWorseRank = UniversalSearchHitDto.builder()
                .canonicalId("job:101")
                .entityType("job")
                .entityId(101L)
                .title("Software Engineer")
                .domainRank(2)
                .rawScore(8.0d)
                .build();

        UniversalSearchHitDto hit2 = UniversalSearchHitDto.builder()
                .canonicalId("job:102")
                .entityType("job")
                .entityId(102L)
                .title("Site Reliability Engineer")
                .domainRank(1)
                .rawScore(9.0d)
                .build();

        CrossDomainDeduplicator.DeduplicationResult result = deduplicator.deduplicate(
                List.of(hit1DuplicateWorseRank, hit1, hit2),
                null
        );

        assertThat(result.initialCount()).isEqualTo(3);
        assertThat(result.duplicatesRemovedCount()).isEqualTo(1);
        assertThat(result.uniqueHits()).hasSize(2);
        assertThat(result.uniqueHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:101", "job:102");
        // Verify that the copy with domainRank 0 was retained
        assertThat(result.uniqueHits().get(0).getDomainRank()).isEqualTo(0);
        assertThat(result.uniqueHits().get(0).getRawScore()).isEqualTo(10.0d);
    }

    @Test
    @DisplayName("Distinct entities with identical titles are strictly preserved and never deduplicated")
    void testPreservesDistinctEntitiesWithIdenticalTitles() {
        UniversalSearchHitDto jobA = UniversalSearchHitDto.builder()
                .canonicalId("job:1")
                .entityType("job")
                .entityId(1L)
                .title("Java Architect")
                .domainRank(0)
                .build();

        UniversalSearchHitDto jobB = UniversalSearchHitDto.builder()
                .canonicalId("job:2")
                .entityType("job")
                .entityId(2L)
                .title("Java Architect")
                .domainRank(1)
                .build();

        CrossDomainDeduplicator.DeduplicationResult result = deduplicator.deduplicate(
                List.of(jobA, jobB),
                null
        );

        assertThat(result.duplicatesRemovedCount()).isEqualTo(0);
        assertThat(result.uniqueHits()).hasSize(2);
        assertThat(result.uniqueHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:1", "job:2");
    }

    @Test
    @DisplayName("Cross-domain entities sharing numeric IDs are preserved and never collide")
    void testPreservesCrossDomainIdenticalNumericIds() {
        UniversalSearchHitDto job10 = UniversalSearchHitDto.builder()
                .canonicalId("job:10")
                .entityType("job")
                .entityId(10L)
                .title("Cloud Lead")
                .domainRank(0)
                .build();

        UniversalSearchHitDto company10 = UniversalSearchHitDto.builder()
                .canonicalId("company:10")
                .entityType("company")
                .entityId(10L)
                .title("Cloud Lead")
                .domainRank(0)
                .build();

        CrossDomainDeduplicator.DeduplicationResult result = deduplicator.deduplicate(
                List.of(job10, company10),
                null
        );

        assertThat(result.duplicatesRemovedCount()).isEqualTo(0);
        assertThat(result.uniqueHits()).hasSize(2);
        assertThat(result.uniqueHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:10", "company:10");
    }

    @Test
    @DisplayName("Tenant isolation: documents from foreign tenant boundaries are filtered during deduplication")
    void testTenantBoundaryFiltering() {
        UniversalSearchHitDto tenantDoc = UniversalSearchHitDto.builder()
                .canonicalId("document:501")
                .entityType("document")
                .entityId(501L)
                .title("Internal Policy")
                .metadata(Map.of("companyId", 100L))
                .domainRank(0)
                .build();

        UniversalSearchHitDto foreignDoc = UniversalSearchHitDto.builder()
                .canonicalId("document:502")
                .entityType("document")
                .entityId(502L)
                .title("Foreign Policy")
                .metadata(Map.of("companyId", 999L))
                .domainRank(1)
                .build();

        CrossDomainDeduplicator.DeduplicationResult result = deduplicator.deduplicate(
                List.of(tenantDoc, foreignDoc),
                100L
        );

        assertThat(result.uniqueHits()).hasSize(1);
        assertThat(result.uniqueHits().get(0).getCanonicalId()).isEqualTo("document:501");
    }

    @Test
    @DisplayName("Empty or malformed candidate list is handled safely")
    void testEmptyAndMalformedInput() {
        CrossDomainDeduplicator.DeduplicationResult emptyRes = deduplicator.deduplicate(List.of(), null);
        assertThat(emptyRes.uniqueHits()).isEmpty();
        assertThat(emptyRes.duplicatesRemovedCount()).isEqualTo(0);

        UniversalSearchHitDto malformed = UniversalSearchHitDto.builder().build();
        CrossDomainDeduplicator.DeduplicationResult malformedRes = deduplicator.deduplicate(List.of(malformed), null);
        assertThat(malformedRes.uniqueHits()).isEmpty();
    }
}

