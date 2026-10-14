package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureAnalyticsSummaryResponse {

    private long totalEvaluations;
    private long enabledEvaluations;
    private long disabledEvaluations;
    private long errorEvaluations;
    private long dependencyFailureEvaluations;

    private double enabledPercentage;
    private double disabledPercentage;
    private double errorPercentage;

    private double averageLatencyMs;
    private double p95LatencyMs;

    private Instant periodStart;
    private Instant periodEnd;
    private String environmentKey;
    private Long companyId;
}
