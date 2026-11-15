package com.hyrrapp.common.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BenchmarkResultDto {
    private String benchmarkId;
    private String workloadProfile;
    private String targetEndpoint;
    private Integer concurrencyLevel;
    private Integer totalRequests;
    private Integer successfulRequests;
    private Integer failedRequests;
    private Double latencyMedianMs;
    private Double latencyP95Ms;
    private Double latencyP99Ms;
    private Double throughputRps;
    private Double cpuUtilizationPercent;
    private Double memoryUtilizationPercent;
    private Integer connectionPoolActive;
    private Boolean sloMet;
    private String correlationId;
    private String executedBy;
    private String createdAt;
}

