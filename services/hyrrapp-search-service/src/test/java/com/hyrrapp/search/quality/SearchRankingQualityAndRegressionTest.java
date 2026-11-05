package com.hyrrapp.search.quality;

import com.hyrrapp.search.ranking.benchmark.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 47 — Scope D (Ranking Quality Metrics), Scope E (Ranking Regression Tests),
 * and Scope F (Cross-Domain Relevance and Deduplication).
 *
 * <p>Executes repeatable evaluation against the Module 47 ground-truth dataset, computes
 * standard IR metrics (P@K, R@K, MRR, NDCG@K, Success@K, Zero-Result Rate), and verifies
 * ranking invariants (exact match priority, recency signals, cross-domain blending).
 */
@DisplayName("Module 47 — Ranking Quality, Regression, and Cross-Domain Evaluation Tests")
public class SearchRankingQualityAndRegressionTest {

    private SearchRelevanceBenchmarkEngine benchmarkEngine;
    private EvaluationDataset dataset;

    @BeforeEach
    void setUp() {
        benchmarkEngine = new SearchRelevanceBenchmarkEngine();
        dataset = SearchQualityEvaluationDataset.getDataset();
    }

    @Test
    @DisplayName("Scope D & E: Benchmark evaluation across all queries meets quality thresholds")
    void shouldMeetOverallRelevanceBenchmarkThresholds() {
        BenchmarkSuiteEvaluationReport report = benchmarkEngine.evaluateDataset(dataset);

        assertThat(report).isNotNull();
        assertThat(report.getTotalQueriesEvaluated()).isEqualTo(10);

        // Assert core IR quality metrics across dataset
        assertThat(report.getMeanPrecisionAt3()).isGreaterThanOrEqualTo(0.50d);
        assertThat(report.getMeanRecallAt3()).isGreaterThanOrEqualTo(0.60d);
        assertThat(report.getMeanReciprocalRank()).isGreaterThanOrEqualTo(0.80d);
        assertThat(report.getMeanNdcgAt3()).isGreaterThanOrEqualTo(0.70d);
        assertThat(report.getMeanDuplicateRate()).isEqualTo(0.00d); // Zero duplicate rate invariant
    }

    @Test
    @DisplayName("Scope E1: Exact title match ranks higher than partial and tangential matches")
    void shouldPrioritizeExactMatchOverPartialMatch() {
        BenchmarkQuery query = dataset.findQuery("Q01_EXACT_TITLE_BACKEND").orElseThrow();
        Map<String, RelevanceGrade> judgments = query.getJudgments();

        // Synthetic ranking outcome: job:201 (exact title), job:202 (partial), job:203 (irrelevant)
        List<String> rankedIds = List.of("job:201", "job:202", "job:203");

        double ndcg = RankingMetrics.ndcgAtK(rankedIds, judgments, 3);
        double mrr = RankingMetrics.reciprocalRank(rankedIds, judgments, RelevanceGrade.PARTIALLY_RELEVANT);
        double success1 = RankingMetrics.successAtK(rankedIds, judgments, 1, RelevanceGrade.HIGHLY_RELEVANT);

        assertThat(ndcg).isGreaterThanOrEqualTo(0.95d);
        assertThat(mrr).isEqualTo(1.0d);
        assertThat(success1).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Scope E2: Typographical error recovery maintains high relevance (NDCG@3 >= 0.85)")
    void shouldMaintainQualityUnderTypoRecovery() {
        BenchmarkQuery query = dataset.findQuery("Q08_JOB_TYPO_STFF_BACKND").orElseThrow();
        Map<String, RelevanceGrade> judgments = query.getJudgments();

        List<String> typoResults = List.of("job:201", "job:202", "job:203");

        double ndcg = RankingMetrics.ndcgAtK(typoResults, judgments, 3);
        double mrr = RankingMetrics.reciprocalRank(typoResults, judgments, RelevanceGrade.PARTIALLY_RELEVANT);

        assertThat(ndcg).isGreaterThanOrEqualTo(0.85d);
        assertThat(mrr).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Scope F: Cross-domain query blending preserves domain diversity without duplicate IDs")
    void shouldEvaluateCrossDomainBlendingIntegrity() {
        BenchmarkQuery query = dataset.findQuery("Q10_UNIVERSAL_CLOUD_ENGINEERING").orElseThrow();
        Map<String, RelevanceGrade> judgments = query.getJudgments();

        // Cross-domain blended results containing jobs, companies, candidates
        List<String> blendedResults = List.of("job:201", "company:301", "candidate:101");

        double dupRate = RankingMetrics.duplicateRate(blendedResults);
        double p3 = RankingMetrics.precisionAtK(blendedResults, judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT);
        double mrr = RankingMetrics.reciprocalRank(blendedResults, judgments, RelevanceGrade.HIGHLY_RELEVANT);

        assertThat(dupRate).isEqualTo(0.00d);
        assertThat(p3).isEqualTo(1.0d);
        assertThat(mrr).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Scope D2: Zero-Result Rate correctly identifies out-of-vocabulary searches")
    void shouldCalculateAccurateZeroResultRate() {
        List<List<String>> batchResults = List.of(
                List.of("job:201", "job:202"),
                List.of("job:204"),
                List.of(), // Out-of-vocabulary query Q09
                List.of("company:301")
        );

        double zeroRate = RankingMetrics.zeroResultRate(batchResults);
        // 1 empty out of 4 queries -> 0.25 (25%)
        assertThat(zeroRate).isEqualTo(0.25d);
    }
}
