package com.hyrrapp.modules.billing.usage.dto;

import com.hyrrapp.modules.billing.usage.PeriodSummaryStatus;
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
public class UsagePeriodSummaryDto {
    private Long id;
    private Long billingAccountId;
    private Long subscriptionId;
    private String metricKey;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private PeriodSummaryStatus status;
    private BigDecimal rawUsageQuantity;
    private BigDecimal adjustmentsQuantity;
    private BigDecimal netUsageQuantity;
    private BigDecimal includedAllowance;
    private BigDecimal rolloverApplied;
    private BigDecimal totalEffectiveAllowance;
    private BigDecimal unusedAllowance;
    private BigDecimal overageQuantity;
    private Boolean isOverageBilled;
    private Integer recalculationCount;
    private String idempotencyKey;
    private LocalDateTime closedAt;
    private String closedBy;
    private String notes;
}
