package com.hyrrapp.search.ranking.benchmark;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Hand-verifiable mathematical correctness unit tests for RankingMetrics (Module 31).
 */
@DisplayName("Module 31 — Ranking Metrics Mathematical Correctness Tests")
class RankingMetricsTest {

    @Test
    @DisplayName("Precision@K: should compute correct precision with hand-calculated example")
    void shouldComputePrecisionAtK() {
        Map<String, RelevanceGrade> judgments = Map.of(
                "doc1", RelevanceGrade.HIGHLY_RELEVANT,
                "doc2", RelevanceGrade.PARTIALLY_RELEVANT,
                "doc3", RelevanceGrade.IRRELEVANT,
                "doc4", RelevanceGrade.IRRELEVANT
        );

        List<String> results = List.of("doc1", "doc3", "doc2", "doc4");

        // Top 2: doc1 (relevant), doc3 (irrelevant) -> 1/2 = 0.5
        double p2 = RankingMetrics.precisionAtK(results, judgments, 2, RelevanceGrade.PARTIALLY_RELEVANT);
        assertThat(p2).isCloseTo(0.5d, within(0.001d));

        // Top 3: doc1 (relevant), doc3 (irrelevant), doc2 (relevant) -> 2/3 ≈ 0.6667
        double p3 = RankingMetrics.precisionAtK(results, judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT);
        assertThat(p3).isCloseTo(0.6667d, within(0.001d));

        // Edge case: K <= 0 or empty list
        assertThat(RankingMetrics.precisionAtK(List.of(), judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(0.0d);
        assertThat(RankingMetrics.precisionAtK(results, judgments, 0, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(0.0d);
    }

    @Test
    @DisplayName("Recall@K: should compute correct recall against total relevant in judgments")
    void shouldComputeRecallAtK() {
        Map<String, RelevanceGrade> judgments = Map.of(
                "doc1", RelevanceGrade.HIGHLY_RELEVANT,
                "doc2", RelevanceGrade.PARTIALLY_RELEVANT,
                "doc3", RelevanceGrade.IRRELEVANT,
                "doc4", RelevanceGrade.HIGHLY_RELEVANT
        ); // Total relevant = 3 (doc1, doc2, doc4)

        List<String> results = List.of("doc1", "doc3", "doc2");

        // Top 2: doc1 (1 relevant) out of 3 total -> 1/3 ≈ 0.3333
        double r2 = RankingMetrics.recallAtK(results, judgments, 2, RelevanceGrade.PARTIALLY_RELEVANT);
        assertThat(r2).isCloseTo(0.3333d, within(0.001d));

        // Top 3: doc1, doc2 (2 relevant) out of 3 total -> 2/3 ≈ 0.6667
        double r3 = RankingMetrics.recallAtK(results, judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT);
        assertThat(r3).isCloseTo(0.6667d, within(0.001d));

        // Edge case: No relevant items in judgment set
        Map<String, RelevanceGrade> allIrrelevant = Map.of("doc1", RelevanceGrade.IRRELEVANT);
        assertThat(RankingMetrics.recallAtK(results, allIrrelevant, 3, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(0.0d);
    }

    @Test
    @DisplayName("Reciprocal Rank: should return 1/rank for first relevant item and 0 if none found")
    void shouldComputeReciprocalRank() {
        Map<String, RelevanceGrade> judgments = Map.of(
                "doc1", RelevanceGrade.HIGHLY_RELEVANT,
                "doc2", RelevanceGrade.PARTIALLY_RELEVANT,
                "doc3", RelevanceGrade.IRRELEVANT
        );

        // First relevant at rank 1 -> 1/1 = 1.0
        assertThat(RankingMetrics.reciprocalRank(List.of("doc1", "doc2"), judgments, RelevanceGrade.PARTIALLY_RELEVANT))
                .isEqualTo(1.0d);

        // First relevant at rank 2 -> 1/2 = 0.5
        assertThat(RankingMetrics.reciprocalRank(List.of("doc3", "doc2", "doc1"), judgments, RelevanceGrade.PARTIALLY_RELEVANT))
                .isEqualTo(0.5d);

        // First relevant at rank 3 -> 1/3 ≈ 0.3333
        assertThat(RankingMetrics.reciprocalRank(List.of("doc3", "doc3", "doc1"), judgments, RelevanceGrade.PARTIALLY_RELEVANT))
                .isCloseTo(0.3333d, within(0.001d));

        // None relevant -> 0.0
        assertThat(RankingMetrics.reciprocalRank(List.of("doc3"), judgments, RelevanceGrade.PARTIALLY_RELEVANT))
                .isEqualTo(0.0d);
    }

    @Test
    @DisplayName("DCG and NDCG: should compute hand-calculated values accurately")
    void shouldComputeDcgAndNdcgHandCalculated() {
        // Ground truth: A:2, B:1, C:0
        Map<String, RelevanceGrade> judgments = Map.of(
                "A", RelevanceGrade.HIGHLY_RELEVANT, // 2
                "B", RelevanceGrade.PARTIALLY_RELEVANT, // 1
                "C", RelevanceGrade.IRRELEVANT // 0
        );

        // Perfect ordering: [A, B, C]
        // Rank 1 (A, grade 2): gain = 2^2 - 1 = 3, discount = log2(2) = 1.0 -> 3.0
        // Rank 2 (B, grade 1): gain = 2^1 - 1 = 1, discount = log2(3) = 1.5849625 -> 0.63092975
        // Rank 3 (C, grade 0): gain = 0 -> 0.0
        // Expected DCG@3 = 3.63092975
        double dcgPerfect = RankingMetrics.discountedCumulativeGainAtK(List.of("A", "B", "C"), judgments, 3);
        assertThat(dcgPerfect).isCloseTo(3.63093d, within(0.0001d));

        double idcg = RankingMetrics.idealDiscountedCumulativeGainAtK(judgments, 3);
        assertThat(idcg).isCloseTo(3.63093d, within(0.0001d));

        double ndcgPerfect = RankingMetrics.ndcgAtK(List.of("A", "B", "C"), judgments, 3);
        assertThat(ndcgPerfect).isEqualTo(1.0d);

        // Suboptimal ordering: [C, A, B]
        // Rank 1 (C, grade 0): 0
        // Rank 2 (A, grade 2): 3 / log2(3) = 3 / 1.5849625 = 1.892789
        // Rank 3 (B, grade 1): 1 / log2(4) = 1 / 2.0 = 0.5
        // Expected DCG@3 = 2.392789
        // Expected NDCG@3 = 2.392789 / 3.63093 ≈ 0.6590
        double dcgSuboptimal = RankingMetrics.discountedCumulativeGainAtK(List.of("C", "A", "B"), judgments, 3);
        assertThat(dcgSuboptimal).isCloseTo(2.39279d, within(0.0001d));

        double ndcgSuboptimal = RankingMetrics.ndcgAtK(List.of("C", "A", "B"), judgments, 3);
        assertThat(ndcgSuboptimal).isCloseTo(0.6590d, within(0.001d));
    }

    @Test
    @DisplayName("Metrics should guard against division by zero, empty collections, and NaN")
    void shouldGuardAgainstDivisionByZeroAndNan() {
        Map<String, RelevanceGrade> emptyJudgments = Map.of();
        List<String> emptyResults = List.of();

        assertThat(RankingMetrics.precisionAtK(emptyResults, emptyJudgments, 3, null)).isEqualTo(0.0d);
        assertThat(RankingMetrics.recallAtK(emptyResults, emptyJudgments, 3, null)).isEqualTo(0.0d);
        assertThat(RankingMetrics.reciprocalRank(emptyResults, emptyJudgments, null)).isEqualTo(0.0d);
        assertThat(RankingMetrics.discountedCumulativeGainAtK(emptyResults, emptyJudgments, 3)).isEqualTo(0.0d);
        assertThat(RankingMetrics.idealDiscountedCumulativeGainAtK(emptyJudgments, 3)).isEqualTo(0.0d);
        assertThat(RankingMetrics.ndcgAtK(emptyResults, emptyJudgments, 3)).isEqualTo(0.0d);
        assertThat(RankingMetrics.duplicateRate(emptyResults)).isEqualTo(0.0d);
    }

    @Test
    @DisplayName("Duplicate Rate: should compute accurate proportion of repeated canonical IDs")
    void shouldComputeDuplicateRate() {
        List<String> results = List.of("job:1", "job:2", "job:1", "job:3", "job:2");
        // 5 total items, 3 unique items -> 2 duplicates / 5 = 0.4
        assertThat(RankingMetrics.duplicateRate(results)).isCloseTo(0.4d, within(0.001d));

        List<String> uniqueResults = List.of("job:1", "job:2", "job:3");
        assertThat(RankingMetrics.duplicateRate(uniqueResults)).isEqualTo(0.0d);
    }

    @Test
    @DisplayName("Success@K: should compute binary presence of relevant result in top K")
    void shouldComputeSuccessAtK() {
        Map<String, RelevanceGrade> judgments = Map.of(
                "doc1", RelevanceGrade.HIGHLY_RELEVANT,
                "doc2", RelevanceGrade.PARTIALLY_RELEVANT,
                "doc3", RelevanceGrade.IRRELEVANT
        );

        // Relevant item at rank 1 -> Success@1 = 1.0, Success@3 = 1.0
        assertThat(RankingMetrics.successAtK(List.of("doc1", "doc3"), judgments, 1, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(1.0d);
        assertThat(RankingMetrics.successAtK(List.of("doc1", "doc3"), judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(1.0d);

        // Irrelevant item at rank 1, relevant at rank 2 -> Success@1 = 0.0, Success@2 = 1.0
        assertThat(RankingMetrics.successAtK(List.of("doc3", "doc2"), judgments, 1, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(0.0d);
        assertThat(RankingMetrics.successAtK(List.of("doc3", "doc2"), judgments, 2, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(1.0d);

        // No relevant items -> Success@K = 0.0
        assertThat(RankingMetrics.successAtK(List.of("doc3"), judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(0.0d);
        assertThat(RankingMetrics.successAtK(List.of(), judgments, 3, RelevanceGrade.PARTIALLY_RELEVANT)).isEqualTo(0.0d);
    }

    @Test
    @DisplayName("Zero-Result Rate: should compute accurate fraction of queries returning empty results")
    void shouldComputeZeroResultRate() {
        List<List<String>> queries = List.of(
                List.of("job:1", "job:2"),
                List.of(),
                List.of("job:3"),
                List.of()
        );
        // 2 empty out of 4 queries -> 0.5
        assertThat(RankingMetrics.zeroResultRate(queries)).isCloseTo(0.5d, within(0.001d));

        assertThat(RankingMetrics.zeroResultRate(List.of(List.of("job:1")))).isEqualTo(0.0d);
        assertThat(RankingMetrics.zeroResultRate(List.of())).isEqualTo(0.0d);
    }
}

