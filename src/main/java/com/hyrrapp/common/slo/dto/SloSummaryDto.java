package com.hyrrapp.common.slo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SloSummaryDto {
    private BigDecimal averageErrorBudgetRemainingPercentage;
    private Long totalSlisCount;
    private Long totalSlosCount;
    private Long approvedSlosCount;
    private Long provisionalSlosCount;
    private Long healthySlosCount;
    private Long atRiskSlosCount;
    private Long budgetExhaustedSlosCount;
    private Long activeAlertsCount;
    private Long criticalAlertsCount;
    private Long highAlertsCount;
    private Map<String, Long> slosByCriticality;
    private Map<String, Long> alertsBySeverity;
    private String governanceStandard;
}

