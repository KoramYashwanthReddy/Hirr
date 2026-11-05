package com.hyrrapp.modules.recommendation.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * High-fidelity deterministic quality metrics for recommendation governance (Module 32).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationQualityMetricsDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String metricDefinitionsVersion;
    private String recommendationRuleVersion;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;

    private long totalImpressions;
    private long totalFeedbacks;
    private long positiveFeedbacks;
    private long negativeFeedbacks;
    private long totalDismissals;
    private long totalActions;
    private long staleRecommendationsCount;
    private long totalEvaluatedRecommendations;
    private long completeExplanationsCount;
    private long dataQualityFailuresCount;
    private long duplicateRecommendationsCount;

    // Rates (percentages bounded 0.0 - 100.0)
    private double feedbackCoverageRate;
    private double positiveFeedbackRate;
    private double dismissalRate;
    private double actionRate;
    private double staleRecommendationRate;
    private double explanationCompletenessRate;
    private double dataQualityFailureRate;
    private double duplicateRecommendationRate;

    private boolean sampleSizeReliable;
    private String sampleSizeWarning;
}

