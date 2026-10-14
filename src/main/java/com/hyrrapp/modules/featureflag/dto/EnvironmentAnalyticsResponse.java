package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentAnalyticsResponse {

    private String environmentKey;
    private String environmentName;
    private String status;
    private long totalEvaluations;
    private long enabledEvaluations;
    private long disabledEvaluations;
    private long errorEvaluations;
    private double enabledPercentage;
    private double averageLatencyMs;
}
