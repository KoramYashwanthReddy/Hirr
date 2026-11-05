package com.hyrrapp.search.ranking.benchmark;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mathematically verified search ranking evaluation metrics (Module 31).
 *
 * <p>Implements standard information retrieval evaluation metrics:
 * <ul>
 *   <li><b>Precision@K:</b> Ratio of relevant items within the top K positions.</li>
 *   <li><b>Recall@K:</b> Ratio of relevant items retrieved in top K relative to total relevant items in ground truth.</li>
 *   <li><b>Mean Reciprocal Rank (MRR):</b> Multiplicative inverse of the rank of the first relevant item (1/rank).</li>
 *   <li><b>Normalized Discounted Cumulative Gain (NDCG@K):</b> Position-discounted graded relevance relative to ideal gain.</li>
 *   <li><b>Duplicate Rate:</b> Proportion of redundant canonical result identifiers in the returned result list.</li>
 * </ul>
 *
 * <p>All implementations strictly guard against {@code NaN}, division-by-zero, negative $K$, and missing judgments.
 */
public final class RankingMetrics {

    private RankingMetrics() {
        // Utility class
    }

    /**
     * Computes Precision at K.
     *
     * <p>Formula:
     * {@code Precision@K = |{d in Top-K : grade(d) >= minRelevantGrade}| / K}
     *
     * @param actualRankedIds ordered result IDs
     * @param judgments ground truth relevance judgments
     * @param k rank threshold (must be > 0)
     * @param minRelevantGrade minimum grade considered relevant (default PARTIALLY_RELEVANT)
     * @return precision value in range [0.0, 1.0]
     */
    public static double precisionAtK(
            List<String> actualRankedIds,
            Map<String, RelevanceGrade> judgments,
            int k,
            RelevanceGrade minRelevantGrade) {

        if (k <= 0 || actualRankedIds == null || actualRankedIds.isEmpty() || judgments == null || judgments.isEmpty()) {
            return 0.0d;
        }

        RelevanceGrade effectiveMin = minRelevantGrade != null ? minRelevantGrade : RelevanceGrade.PARTIALLY_RELEVANT;
        int limit = Math.min(k, actualRankedIds.size());
        int relevantCount = 0;

        for (int i = 0; i < limit; i++) {
            String id = actualRankedIds.get(i);
            RelevanceGrade grade = judgments.get(id);
            if (grade != null && grade.isRelevantAtLeast(effectiveMin)) {
                relevantCount++;
            }
        }

        return (double) relevantCount / (double) k;
    }

    /**
     * Computes Recall at K.
     *
     * <p>Formula:
     * {@code Recall@K = |{d in Top-K : grade(d) >= minRelevantGrade}| / |{d in Judgments : grade(d) >= minRelevantGrade}|}
     *
     * @param actualRankedIds ordered result IDs
     * @param judgments ground truth relevance judgments
     * @param k rank threshold (must be > 0)
     * @param minRelevantGrade minimum grade considered relevant
     * @return recall value in range [0.0, 1.0]
     */
    public static double recallAtK(
            List<String> actualRankedIds,
            Map<String, RelevanceGrade> judgments,
            int k,
            RelevanceGrade minRelevantGrade) {

        if (k <= 0 || judgments == null || judgments.isEmpty()) {
            return 0.0d;
        }

        RelevanceGrade effectiveMin = minRelevantGrade != null ? minRelevantGrade : RelevanceGrade.PARTIALLY_RELEVANT;
        int totalRelevant = 0;
        for (RelevanceGrade grade : judgments.values()) {
            if (grade != null && grade.isRelevantAtLeast(effectiveMin)) {
                totalRelevant++;
            }
        }

        if (totalRelevant == 0) {
            return 0.0d;
        }

        if (actualRankedIds == null || actualRankedIds.isEmpty()) {
            return 0.0d;
        }

        int limit = Math.min(k, actualRankedIds.size());
        int foundRelevant = 0;

        for (int i = 0; i < limit; i++) {
            String id = actualRankedIds.get(i);
            RelevanceGrade grade = judgments.get(id);
            if (grade != null && grade.isRelevantAtLeast(effectiveMin)) {
                foundRelevant++;
            }
        }

        return (double) foundRelevant / (double) totalRelevant;
    }

    /**
     * Computes Reciprocal Rank (RR) for a single query.
     *
     * <p>Formula:
     * {@code RR = 1 / rank_first_relevant}, or 0.0 if no relevant result is present.
     *
     * @param actualRankedIds ordered result IDs
     * @param judgments ground truth relevance judgments
     * @param minRelevantGrade minimum grade considered relevant
     * @return reciprocal rank in range [0.0, 1.0]
     */
    public static double reciprocalRank(
            List<String> actualRankedIds,
            Map<String, RelevanceGrade> judgments,
            RelevanceGrade minRelevantGrade) {

        if (actualRankedIds == null || actualRankedIds.isEmpty() || judgments == null || judgments.isEmpty()) {
            return 0.0d;
        }

        RelevanceGrade effectiveMin = minRelevantGrade != null ? minRelevantGrade : RelevanceGrade.PARTIALLY_RELEVANT;

        for (int i = 0; i < actualRankedIds.size(); i++) {
            String id = actualRankedIds.get(i);
            RelevanceGrade grade = judgments.get(id);
            if (grade != null && grade.isRelevantAtLeast(effectiveMin)) {
                return 1.0d / (double) (i + 1);
            }
        }

        return 0.0d;
    }

    /**
     * Computes Discounted Cumulative Gain at K (DCG@K).
     *
     * <p>Standard formulation with exponential gain and logarithmic position discount:
     * {@code DCG@K = sum_{i=1}^{min(K, |results|)} (2^grade(d_i) - 1) / log2(i + 1)}
     *
     * @param actualRankedIds ordered result IDs
     * @param judgments ground truth relevance judgments
     * @param k rank threshold
     * @return discounted cumulative gain >= 0.0
     */
    public static double discountedCumulativeGainAtK(
            List<String> actualRankedIds,
            Map<String, RelevanceGrade> judgments,
            int k) {

        if (k <= 0 || actualRankedIds == null || actualRankedIds.isEmpty() || judgments == null || judgments.isEmpty()) {
            return 0.0d;
        }

        int limit = Math.min(k, actualRankedIds.size());
        double dcg = 0.0d;

        for (int i = 0; i < limit; i++) {
            String id = actualRankedIds.get(i);
            RelevanceGrade grade = judgments.get(id);
            int gradeValue = grade != null ? grade.getValue() : 0;

            if (gradeValue > 0) {
                double gain = Math.pow(2.0d, gradeValue) - 1.0d;
                double discount = Math.log(i + 2) / Math.log(2.0d); // log2(i + 2)
                dcg += gain / discount;
            }
        }

        return dcg;
    }

    /**
     * Computes Ideal Discounted Cumulative Gain at K (IDCG@K).
     *
     * <p>Sorts all judged grades in descending order and calculates DCG@K over the ideal ordering.
     */
    public static double idealDiscountedCumulativeGainAtK(
            Map<String, RelevanceGrade> judgments,
            int k) {

        if (k <= 0 || judgments == null || judgments.isEmpty()) {
            return 0.0d;
        }

        List<Integer> sortedGrades = new ArrayList<>(judgments.size());
        for (RelevanceGrade grade : judgments.values()) {
            if (grade != null && grade.getValue() > 0) {
                sortedGrades.add(grade.getValue());
            }
        }

        sortedGrades.sort(Collections.reverseOrder());
        int limit = Math.min(k, sortedGrades.size());
        double idcg = 0.0d;

        for (int i = 0; i < limit; i++) {
            int gradeValue = sortedGrades.get(i);
            double gain = Math.pow(2.0d, gradeValue) - 1.0d;
            double discount = Math.log(i + 2) / Math.log(2.0d); // log2(i + 2)
            idcg += gain / discount;
        }

        return idcg;
    }

    /**
     * Computes Normalized Discounted Cumulative Gain at K (NDCG@K).
     *
     * <p>Formula:
     * {@code NDCG@K = DCG@K / IDCG@K}
     *
     * @param actualRankedIds ordered result IDs
     * @param judgments ground truth relevance judgments
     * @param k rank threshold
     * @return NDCG value in range [0.0, 1.0]
     */
    public static double ndcgAtK(
            List<String> actualRankedIds,
            Map<String, RelevanceGrade> judgments,
            int k) {

        if (k <= 0 || actualRankedIds == null || actualRankedIds.isEmpty() || judgments == null || judgments.isEmpty()) {
            return 0.0d;
        }

        double idcg = idealDiscountedCumulativeGainAtK(judgments, k);
        if (idcg <= 0.0d) {
            return 0.0d;
        }

        double dcg = discountedCumulativeGainAtK(actualRankedIds, judgments, k);
        double ndcg = dcg / idcg;

        if (Double.isNaN(ndcg) || ndcg < 0.0d) {
            return 0.0d;
        }
        return Math.min(1.0d, ndcg);
    }

    /**
     * Computes the proportion of duplicate result IDs in the result list.
     *
     * @param actualRankedIds ordered result IDs
     * @return duplicate rate in range [0.0, 1.0]
     */
    public static double duplicateRate(List<String> actualRankedIds) {
        if (actualRankedIds == null || actualRankedIds.isEmpty()) {
            return 0.0d;
        }

        Set<String> uniqueIds = new HashSet<>(actualRankedIds);
        int duplicates = actualRankedIds.size() - uniqueIds.size();
        return (double) duplicates / (double) actualRankedIds.size();
    }

    /**
     * Computes Success at K (binary presence of at least one relevant result in top K).
     *
     * @param actualRankedIds ordered result IDs
     * @param judgments ground truth relevance judgments
     * @param k rank threshold (must be > 0)
     * @param minRelevantGrade minimum grade considered relevant (default PARTIALLY_RELEVANT)
     * @return 1.0 if at least one relevant result appears in top K, else 0.0
     */
    public static double successAtK(
            List<String> actualRankedIds,
            Map<String, RelevanceGrade> judgments,
            int k,
            RelevanceGrade minRelevantGrade) {

        if (k <= 0 || actualRankedIds == null || actualRankedIds.isEmpty() || judgments == null || judgments.isEmpty()) {
            return 0.0d;
        }

        RelevanceGrade effectiveMin = minRelevantGrade != null ? minRelevantGrade : RelevanceGrade.PARTIALLY_RELEVANT;
        int limit = Math.min(k, actualRankedIds.size());

        for (int i = 0; i < limit; i++) {
            String id = actualRankedIds.get(i);
            RelevanceGrade grade = judgments.get(id);
            if (grade != null && grade.isRelevantAtLeast(effectiveMin)) {
                return 1.0d;
            }
        }

        return 0.0d;
    }

    /**
     * Computes the zero-result rate across a collection of executed query result sets.
     *
     * @param allResults list of query result lists
     * @return proportion of queries that returned zero results in range [0.0, 1.0]
     */
    public static double zeroResultRate(List<? extends List<?>> allResults) {
        if (allResults == null || allResults.isEmpty()) {
            return 0.0d;
        }

        int emptyCount = 0;
        for (List<?> results : allResults) {
            if (results == null || results.isEmpty()) {
                emptyCount++;
            }
        }

        return (double) emptyCount / (double) allResults.size();
    }
}

