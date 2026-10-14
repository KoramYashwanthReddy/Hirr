package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureDetailAnalyticsResponse {

    private Long featureId;
    private String featureKey;
    private String featureName;
    private String status;

    private long totalEvaluations;
    private long enabledEvaluations;
    private long disabledEvaluations;
    private long errorEvaluations;
    private long dependencyFailures;

    private double enabledPercentage;
    private double disabledPercentage;
    private double errorPercentage;

    private double averageLatencyMs;
    private double p95LatencyMs;

    private Map<String, Long> reasonDistribution;
    private List<EvaluationEventItemDto> recentEvents;

    private Instant periodStart;
    private Instant periodEnd;
}
