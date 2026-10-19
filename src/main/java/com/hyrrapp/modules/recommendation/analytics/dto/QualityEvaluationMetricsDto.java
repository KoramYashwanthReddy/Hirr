package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Standard offline and online recommendation quality evaluation metrics:
 * Precision@K, MRR, NDCG@K, Catalog Coverage, Diversity, and Freshness.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityEvaluationMetricsDto {

    // Ranking Metrics
    private int evalK;                   // Evaluation cutoff K (e.g., 5 or 10)
    private Double precisionAtK;         // Precision@K (0.0 to 1.0)
    private Double meanReciprocalRank;   // MRR (0.0 to 1.0)
    private Double ndcgAtK;              // Normalized Discounted Cumulative Gain@K (0.0 to 1.0)

    // Catalog & Serendipity Metrics
    private double catalogCoverage;      // Percentage of active entities recommended (0.0 to 100.0)
    private long totalActiveCatalogEntities;
    private long uniqueEntitiesRecommended;

    // Diversity Metrics
    private double intraListDiversity;   // Average pairwise diversity distance (0.0 to 1.0)
    private Map<String, Double> companyConcentrationDistribution;

    // Freshness Metrics
    private double freshnessRate7d;      // Percentage of recommended items published <= 7 days ago
    private double avgFreshnessAgeDays;  // Mean age of recommended items in days

    // Methodology & Validity
    private SampleStatus sampleStatus;
    private int evaluatedQueryCount;
    private String relevanceGradingRubric;
    private String methodologyNotes;
}
