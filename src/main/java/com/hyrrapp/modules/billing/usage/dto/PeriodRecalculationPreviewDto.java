package com.hyrrapp.modules.billing.usage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PeriodRecalculationPreviewDto {
    private Long periodSummaryId;
    private Long billingAccountId;
    private String metricKey;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private BigDecimal currentRawUsage;
    private BigDecimal recalculatedRawUsage;
    private BigDecimal currentNetUsage;
    private BigDecimal recalculatedNetUsage;
    private BigDecimal currentAllowance;
    private BigDecimal currentOverageQuantity;
    private BigDecimal recalculatedOverageQuantity;
    private BigDecimal currentRolloverQuantity;
    private BigDecimal recalculatedRolloverQuantity;
    private BigDecimal usageDelta;
    private Boolean discrepancyDetected;
    private String explanation;
}
