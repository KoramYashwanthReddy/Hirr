package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalResultBlender;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainDeduplicator;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainDiversifier;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainResultProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test suite for Module 29 — Cross-Domain Relevance, Diversification,
 * and Deduplication (Module 31).
 */
@DisplayName("Module 31 — Cross-Domain Ranking Regression Tests")
class CrossDomainRankingRegressionTest {

    private SearchRelevanceBenchmarkEngine benchmarkEngine;
    private CrossDomainResultProcessor crossDomainProcessor;
    private UniversalResultBlender resultBlender;
    private EvaluationDataset dataset;

    @BeforeEach
    void setUp() {
        CrossDomainDeduplicator deduplicator = new CrossDomainDeduplicator();
        CrossDomainDiversifier diversifier = new CrossDomainDiversifier();
        crossDomainProcessor = new CrossDomainResultProcessor(deduplicator, diversifier, null);
        resultBlender = new UniversalResultBlender(crossDomainProcessor);

        benchmarkEngine = new SearchRelevanceBenchmarkEngine(null, crossDomainProcessor, resultBlender, null);
        dataset = StandardRelevanceBenchmarkDatasets.canonicalDataset();
    }

    @Test
    @DisplayName("Should maintain high cross-domain relevance ranking (NDCG@3 >= 0.85) on multi-domain query")
    void shouldEvaluateUniversalQueryCloudInfra() {
        BenchmarkQuery query = dataset.findQuery("UNIVERSAL_01_CLOUD_INFRA").orElseThrow();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("reg-univ-01")
                .sanitizedQuery(query.getQueryText())
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(10)
                .build();

        // Run universal cross-domain search
        QueryResultEvaluation eval = benchmarkEngine.evaluateDataset(
                EvaluationDataset.builder()
                        .datasetVersion("SUBSET")
                        .queries(List.of(query))
                        .build()
        ).getQueryEvaluations().get(0);

        assertThat(eval.getReturnedResultIds()).isNotEmpty();
        assertThat(eval.isTopResultMatchesExpected()).isTrue();
        assertThat(eval.getNdcgAtK().get(3)).isGreaterThanOrEqualTo(0.85d);
        assertThat(eval.getReciprocalRank()).isEqualTo(1.0d);
        assertThat(eval.getDuplicateRate()).isEqualTo(0.0d);
    }

    @Test
    @DisplayName("Should deduplicate duplicate canonical IDs while preserving distinct entities with same numeric ID")
    void shouldDeduplicateCanonicalIdsAndPreserveDistinctEntities() {
        UniversalSearchHitDto job100 = createHit("job:100", "job", 100L, 0, 4.0d, "Title Job");
        UniversalSearchHitDto dupJob100 = createHit("job:100", "job", 100L, 2, 2.5d, "Title Job");
        UniversalSearchHitDto comp100 = createHit("company:100", "company", 100L, 0, 3.5d, "Company 100");

        SearchSortOption sort = SearchSortOption.builder()
                .canonicalKey("relevance")
                .openSearchFieldPath("_score")
                .direction("DESC")
                .build();

        CrossDomainResultProcessor.ProcessingResult result = crossDomainProcessor.process(
                List.of(job100, dupJob100, comp100), sort, 10, 2, null
        );

        List<String> canonicalIds = result.blendedHits().stream()
                .map(UniversalSearchHitDto::getCanonicalId)
                .toList();

        // job:100 duplicate removed, company:100 preserved
        assertThat(canonicalIds).containsExactly("job:100", "company:100");
        assertThat(result.diagnostics().getDuplicatesRemovedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should apply domain burst limiting (max 2 consecutive per domain) in multi-domain relevance search")
    void shouldApplyDomainBurstLimiting() {
        UniversalSearchHitDto j1 = createHit("job:1", "job", 1L, 0, 5.0d, "Job 1");
        UniversalSearchHitDto j2 = createHit("job:2", "job", 2L, 1, 4.8d, "Job 2");
        UniversalSearchHitDto j3 = createHit("job:3", "job", 3L, 2, 4.6d, "Job 3");
        UniversalSearchHitDto c1 = createHit("company:1", "company", 1L, 3, 4.0d, "Comp 1");

        SearchSortOption sort = SearchSortOption.builder()
                .canonicalKey("relevance")
                .openSearchFieldPath("_score")
                .direction("DESC")
                .build();

        CrossDomainResultProcessor.ProcessingResult result = crossDomainProcessor.process(
                List.of(j1, j2, j3, c1), sort, 10, 2, null
        );

        List<String> domains = result.blendedHits().stream()
                .map(UniversalSearchHitDto::getEntityType)
                .toList();

        // 3 jobs in a row would violate maxConsecutivePerDomain=2, so company:1 is interleaved after 2 jobs
        assertThat(domains).containsExactly("job", "job", "company", "job");
        assertThat(result.diagnostics().isDiversificationApplied()).isTrue();
    }

    @Test
    @DisplayName("Should preserve explicit sort options (date_desc) without relevance override or diversification")
    void shouldPreserveExplicitSortOrder() {
        UniversalSearchHitDto j1 = createHit("job:1", "job", 1L, 0, 5.0d, "Job 1");
        j1.setTimestamp(LocalDateTime.of(2026, 1, 10, 10, 0));

        UniversalSearchHitDto j2 = createHit("job:2", "job", 2L, 1, 4.8d, "Job 2");
        j2.setTimestamp(LocalDateTime.of(2026, 2, 10, 10, 0)); // Newer

        UniversalSearchHitDto c1 = createHit("company:1", "company", 1L, 0, 4.0d, "Comp 1");
        c1.setTimestamp(LocalDateTime.of(2026, 3, 10, 10, 0)); // Newest

        SearchSortOption dateDescSort = SearchSortOption.builder()
                .canonicalKey("date_desc")
                .openSearchFieldPath("postedAt")
                .direction("DESC")
                .build();

        CrossDomainResultProcessor.ProcessingResult result = crossDomainProcessor.process(
                List.of(j1, j2, c1), dateDescSort, 10, 2, null
        );

        List<String> canonicalIds = result.blendedHits().stream()
                .map(UniversalSearchHitDto::getCanonicalId)
                .toList();

        // Ordered strictly by date descending: c1 (March) -> j2 (Feb) -> j1 (Jan)
        assertThat(canonicalIds).containsExactly("company:1", "job:2", "job:1");
        assertThat(result.diagnostics().isDiversificationApplied()).isFalse();
        assertThat(result.diagnostics().getDiversificationSkippedReason()).isEqualTo("EXPLICIT_NON_RELEVANCE_SORT");
    }

    private UniversalSearchHitDto createHit(String canonicalId, String domain, Long entityId, int rank, Double score, String title) {
        int priority = switch (domain != null ? domain.toLowerCase() : "") {
            case "job" -> 1;
            case "company" -> 2;
            case "candidate" -> 3;
            case "document" -> 4;
            default -> 99;
        };

        return UniversalSearchHitDto.builder()
                .canonicalId(canonicalId)
                .entityType(domain)
                .entityId(entityId)
                .title(title)
                .domainRank(rank)
                .domainPriority(priority)
                .rawScore(score)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
