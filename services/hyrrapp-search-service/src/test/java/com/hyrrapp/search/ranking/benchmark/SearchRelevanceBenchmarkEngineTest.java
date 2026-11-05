package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.config.SearchRankingAuditService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SearchRelevanceBenchmarkEngine} in Module 31.
 */
@DisplayName("Module 31 — Search Relevance Benchmark Engine Tests")
class SearchRelevanceBenchmarkEngineTest {

    private SearchRelevanceBenchmarkEngine benchmarkEngine;
    private SearchRankingConfigurationService configurationService;

    @BeforeEach
    void setUp() {
        SearchRankingProperties properties = new SearchRankingProperties();
        SearchRankingAuditService auditService = new SearchRankingAuditService();
        SearchRankingConfigurationServiceImpl configImpl = new SearchRankingConfigurationServiceImpl(properties, auditService);
        configImpl.initialize();
        configurationService = configImpl;

        benchmarkEngine = new SearchRelevanceBenchmarkEngine(
                null,
                null,
                null,
                configurationService
        );
    }

    @Test
    @DisplayName("executeCanonicalBenchmark produces passing suite meeting all quality thresholds")
    void shouldExecuteCanonicalBenchmarkSuccessfully() {
        BenchmarkSuiteEvaluationReport report = benchmarkEngine.executeCanonicalBenchmark();

        assertThat(report).isNotNull();
        assertThat(report.getDatasetVersion()).isEqualTo("HUSP_EVAL_DATASET_V1");
        assertThat(report.getTotalQueriesEvaluated()).isEqualTo(7);
        assertThat(report.isAllExpectationsMet()).isTrue();
        assertThat(report.getFailedQueryIds()).isEmpty();

        // Quality thresholds
        assertThat(report.getMeanNdcgAt3()).isGreaterThanOrEqualTo(SearchRelevanceBenchmarkEngine.MIN_ACCEPTABLE_MEAN_NDCG3);
        assertThat(report.getMeanNdcgAt5()).isGreaterThanOrEqualTo(0.80d);
        assertThat(report.getMeanReciprocalRank()).isGreaterThanOrEqualTo(SearchRelevanceBenchmarkEngine.MIN_ACCEPTABLE_MEAN_MRR);
        assertThat(report.getMeanDuplicateRate()).isLessThanOrEqualTo(SearchRelevanceBenchmarkEngine.MAX_ACCEPTABLE_DUPLICATE_RATE);

        // Precision & Recall
        assertThat(report.getMeanPrecisionAt3()).isGreaterThan(0.50d);
        assertThat(report.getMeanRecallAt3()).isGreaterThan(0.50d);

        // Domain summaries
        assertThat(report.getDomainSummaries()).containsKeys("CANDIDATE", "JOB", "COMPANY", "DOCUMENT", "CROSS_DOMAIN");

        for (DomainEvaluationSummary summary : report.getDomainSummaries().values()) {
            assertThat(summary.getEvaluatedQueryCount()).isPositive();
            assertThat(summary.getMeanNdcgAt3()).isGreaterThanOrEqualTo(0.80d);
            assertThat(summary.getMeanReciprocalRank()).isGreaterThanOrEqualTo(0.80d);
            assertThat(summary.isDomainExpectationsMet()).isTrue();
        }

        // Query evaluations
        assertThat(report.getQueryEvaluations()).hasSize(7);
        for (QueryResultEvaluation eval : report.getQueryEvaluations()) {
            assertThat(eval.isTopResultMatchesExpected()).isTrue();
            assertThat(eval.getReciprocalRank()).isGreaterThanOrEqualTo(1.0d);
            assertThat(eval.getDuplicateRate()).isEqualTo(0.0d);
        }
    }

    @Test
    @DisplayName("getLatestReport caches and returns most recently executed report")
    void shouldCacheAndReturnLatestReport() {
        BenchmarkSuiteEvaluationReport firstRun = benchmarkEngine.executeCanonicalBenchmark();
        BenchmarkSuiteEvaluationReport cached = benchmarkEngine.getLatestReport();

        assertThat(cached).isSameAs(firstRun);
    }

    @Test
    @DisplayName("evaluateDataset rejects null or empty datasets")
    void shouldRejectInvalidDataset() {
        assertThatThrownBy(() -> benchmarkEngine.evaluateDataset(null))
                .isInstanceOf(IllegalArgumentException.class);

        EvaluationDataset emptyDataset = EvaluationDataset.builder()
                .datasetVersion("EMPTY_V1")
                .queries(Collections.emptyList())
                .build();

        assertThatThrownBy(() -> benchmarkEngine.evaluateDataset(emptyDataset))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Engine flags regression if query fails top expected rank")
    void shouldFlagFailedExpectationOnRegression() {
        BenchmarkQuery failingQuery = BenchmarkQuery.builder()
                .queryId("FAIL-001")
                .description("Query with non-matching top result expectation")
                .targetDomain(SearchEntityType.CANDIDATE)
                .queryText("Java Architect")
                .judgments(java.util.Map.of("cand-unexpected-id", RelevanceGrade.HIGHLY_RELEVANT))
                .expectedTopOrdering(List.of("cand-non-existent-id")) // Expectation won't match
                .build();

        EvaluationDataset customDataset = EvaluationDataset.builder()
                .datasetVersion("FAILING_DATASET_V1")
                .queries(List.of(failingQuery))
                .build();

        BenchmarkSuiteEvaluationReport report = benchmarkEngine.evaluateDataset(customDataset);

        assertThat(report.isAllExpectationsMet()).isFalse();
        assertThat(report.getFailedQueryIds()).contains("FAIL-001");
    }
}
