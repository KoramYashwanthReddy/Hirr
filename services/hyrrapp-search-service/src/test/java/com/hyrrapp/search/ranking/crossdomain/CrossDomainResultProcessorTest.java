package com.hyrrapp.search.ranking.crossdomain;

import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CrossDomainResultProcessorTest {

    private CrossDomainResultProcessor processor;
    private SearchSortOption relevanceSort;
    private SearchSortOption dateDescSort;

    @BeforeEach
    void setUp() {
        processor = new CrossDomainResultProcessor(new CrossDomainDeduplicator(), new CrossDomainDiversifier());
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
    @DisplayName("Executes full cross-domain pipeline with deduplication, RPI ordering, diversification, and diagnostics")
    void testFullPipelineExecution() {
        UniversalSearchHitDto job1 = UniversalSearchHitDto.builder()
                .canonicalId("job:101").entityType("job").entityId(101L).title("Job 1").subtitle("Acme").domainRank(0).domainPriority(1).rawScore(10.0).build();
        UniversalSearchHitDto job1Duplicate = UniversalSearchHitDto.builder()
                .canonicalId("job:101").entityType("job").entityId(101L).title("Job 1").subtitle("Acme").domainRank(2).domainPriority(1).rawScore(8.0).build();
        UniversalSearchHitDto job2 = UniversalSearchHitDto.builder()
                .canonicalId("job:102").entityType("job").entityId(102L).title("Job 2").subtitle("Acme").domainRank(1).domainPriority(1).rawScore(9.0).build();
        UniversalSearchHitDto company1 = UniversalSearchHitDto.builder()
                .canonicalId("company:201").entityType("company").entityId(201L).title("Company 1").domainRank(0).domainPriority(2).rawScore(12.0).build();

        CrossDomainResultProcessor.ProcessingResult result = processor.process(
                List.of(job1, job1Duplicate, job2, company1),
                relevanceSort,
                10,
                2,
                null
        );

        assertThat(result.blendedHits()).hasSize(3); // 1 duplicate removed
        assertThat(result.blendedHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("job:101", "company:201", "job:102");

        CrossDomainExecutionDiagnosticsDto diag = result.diagnostics();
        assertThat(diag.getPolicyId()).isEqualTo(CrossDomainScorePolicy.POLICY_ID);
        assertThat(diag.getScoreComparabilityState()).isEqualTo(CrossDomainScorePolicy.SCORE_COMPATIBILITY_STATUS);
        assertThat(diag.getInitialHitCount()).isEqualTo(4);
        assertThat(diag.getDeduplicatedHitCount()).isEqualTo(3);
        assertThat(diag.getDuplicatesRemovedCount()).isEqualTo(1);
        assertThat(diag.getFinalBlendedCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("Shared cross-domain sort orders by timestamp and skips diversification")
    void testSharedSortOrderingAndDiversificationBypass() {
        UniversalSearchHitDto olderJob = UniversalSearchHitDto.builder()
                .canonicalId("job:1").entityType("job").entityId(1L)
                .timestamp(LocalDateTime.of(2026, 3, 1, 10, 0))
                .domainRank(0).domainPriority(1).build();

        UniversalSearchHitDto newerCompany = UniversalSearchHitDto.builder()
                .canonicalId("company:2").entityType("company").entityId(2L)
                .timestamp(LocalDateTime.of(2026, 3, 20, 10, 0))
                .domainRank(0).domainPriority(2).build();

        CrossDomainResultProcessor.ProcessingResult result = processor.process(
                List.of(olderJob, newerCompany),
                dateDescSort,
                10,
                2,
                null
        );

        assertThat(result.blendedHits()).extracting(UniversalSearchHitDto::getCanonicalId)
                .containsExactly("company:2", "job:1"); // newer first
        assertThat(result.diagnostics().isDiversificationApplied()).isFalse();
        assertThat(result.diagnostics().getDiversificationSkippedReason()).isEqualTo("EXPLICIT_NON_RELEVANCE_SORT");
    }

    @Test
    @DisplayName("Truncates final blended list to maxBlendedResults without corrupting diagnostics")
    void testMaxBlendedResultsTruncation() {
        UniversalSearchHitDto j1 = UniversalSearchHitDto.builder().canonicalId("job:1").entityType("job").entityId(1L).domainRank(0).domainPriority(1).build();
        UniversalSearchHitDto j2 = UniversalSearchHitDto.builder().canonicalId("job:2").entityType("job").entityId(2L).domainRank(1).domainPriority(1).build();
        UniversalSearchHitDto j3 = UniversalSearchHitDto.builder().canonicalId("job:3").entityType("job").entityId(3L).domainRank(2).domainPriority(1).build();

        CrossDomainResultProcessor.ProcessingResult result = processor.process(
                List.of(j1, j2, j3),
                relevanceSort,
                2, // Max 2
                1,
                null
        );

        assertThat(result.blendedHits()).hasSize(2);
        assertThat(result.diagnostics().getFinalBlendedCount()).isEqualTo(2);
        assertThat(result.diagnostics().getDeduplicatedHitCount()).isEqualTo(3);
    }
}

