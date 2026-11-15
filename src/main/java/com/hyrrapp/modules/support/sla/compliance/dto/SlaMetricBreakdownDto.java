package com.hyrrapp.modules.support.sla.compliance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaMetricBreakdownDto {

    private long totalEvaluated;
    private long metCount;
    private long breachedCount;
    private long overdueCount;
    private long excludedInProgressCount;
    private long excludedCancelledCount;
    private double complianceRate;
    private String numeratorDefinition;
    private String denominatorDefinition;
}

