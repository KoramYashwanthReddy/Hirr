package com.hyrrapp.common.acceptance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DimensionScorecardDto {
    private String dimension;
    private String dimensionName;
    private String verdict; // PASS, FAIL, CONDITIONAL
    private Integer totalScenarios;
    private Integer passedScenarios;
    private Integer failedScenarios;
    private Integer openDefects;
    private String measuredSummary;
    private Double complianceRate;
}

