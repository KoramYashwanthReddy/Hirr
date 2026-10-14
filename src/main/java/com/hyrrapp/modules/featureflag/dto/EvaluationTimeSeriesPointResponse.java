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
public class EvaluationTimeSeriesPointResponse {

    private Instant timestamp;
    private String bucketLabel;
    private long totalEvaluations;
    private long enabledEvaluations;
    private long disabledEvaluations;
    private long errorEvaluations;
    private double averageLatencyMs;
}
