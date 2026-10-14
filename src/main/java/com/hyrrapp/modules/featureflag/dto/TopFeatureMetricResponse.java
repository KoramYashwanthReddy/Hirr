package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopFeatureMetricResponse {

    private String featureKey;
    private String featureName;
    private long totalEvaluations;
    private long enabledEvaluations;
    private long disabledEvaluations;
    private double enabledPercentage;
    private double averageLatencyMs;
}
