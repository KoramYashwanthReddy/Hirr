package com.hyrrapp.modules.billing.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueExecutiveSummaryDto {
    private String currency;
    private BigDecimal currentMrr;
    private BigDecimal currentArr;
    private BigDecimal newMrr;
    private BigDecimal expansionMrr;
    private BigDecimal contractionMrr;
    private BigDecimal churnedMrr;
    private BigDecimal netNewMrr;
    private long activePayingSubscriptions;
    private long activeBillingAccounts;
    private BigDecimal arpa;
    private BigDecimal arps;
    private double mrrGrowthPercent;
    private double subscriptionGrowthPercent;

    @Builder.Default
    private Map<String, BigDecimal> currencyBreakdown = new HashMap<>();

    private String reportingPeriod;
    private LocalDateTime reportingCutoff;
    private String dataCompleteness;
}
