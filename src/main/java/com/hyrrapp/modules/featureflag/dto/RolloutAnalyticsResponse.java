package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolloutAnalyticsResponse {

    private Long rolloutId;
    private String rolloutName;
    private int configuredPercentage;
    private String rolloutUnit;
    private String status;

    private long totalEvaluations;
    private long qualifiedEvaluations;
    private long excludedEvaluations;
    private long errorEvaluations;
    private double observedQualifiedPercentage;
}
