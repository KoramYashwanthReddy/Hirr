package com.hyrrapp.common.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationSummaryDto {
    private Long totalSuites;
    private Long passedSuites;
    private Long failedSuites;
    private Long totalScenariosExecuted;
    private Long passedScenarios;
    private Long failedScenarios;
    private Double overallPassRate;
    private String monolithIntegrityStatus; // HEALTHY, DEGRADED, FAILED
    private List<BoundaryHealthDto> boundaryCoverage;
    private IntegrationTestSuiteDto latestSuite;
}

