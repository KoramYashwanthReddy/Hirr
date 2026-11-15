package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoadRecoverySummaryDto {
    private Long totalExperiments;
    private Long completedExperiments;
    private Long failedExperiments;
    private Long totalRequestsProcessed;
    private Double averageThroughputRps;
    private Double averageP95LatencyMs;
    private Long totalChaosInjections;
    private Long totalDrDrills;
    private Double averageRtoSeconds;
    private Double averageRpoSeconds;
    private String enterpriseResilienceVerdict; // RESILIENT, CONDITIONALLY_RESILIENT, VULNERABLE
    private List<WorkloadProfileScorecardDto> profileScorecards;
    private LoadExperimentDto latestExperiment;
}

