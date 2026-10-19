package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.MetricTimeWindow;
import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * High-level executive overview of recommendation system quality, engagement, and exposure.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationMetricsSummaryDto {

    private MetricTimeWindow timeWindow;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;
    private String categoryFilter;
    private Long companyId;

    // Exposure Metrics
    private long totalImpressions;
    private long uniqueUsersExposed;
    private double avgRecommendationsPerUser;
    private double emptyResultRate;
    private double duplicateSuppressionRate;
    private long totalSuppressedCount;

    // Core Engagement
    private double clickThroughRate; // CTR %
    private double saveRate;         // %
    private double dismissalRate;    // %
    private double applicationRate;  // %
    private double positiveFeedbackRatio; // %

    // Quality Indicators
    private Double precisionAtK;     // @5
    private Double meanReciprocalRank; // MRR
    private Double ndcgAtK;          // @5
    private Double catalogCoverage;  // %
    private Double freshnessRate7d;  // %

    // Performance Overview
    private double avgLatencyMs;
    private double cacheHitRate;     // %
    private double errorRate;        // %

    // Statistical Validity
    private SampleStatus sampleStatus;
    private int sampleCount;
    private String limitationsNotice;
    private LocalDateTime generatedAt;
}
