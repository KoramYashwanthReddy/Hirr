package com.hyrrapp.modules.support.sla.compliance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaBreachSummaryDto {

    private long totalConfirmedBreaches;
    private long firstResponseBreaches;
    private long resolutionBreaches;
    private double overallBreachRate;
    private long resolvedLateCount;
}

