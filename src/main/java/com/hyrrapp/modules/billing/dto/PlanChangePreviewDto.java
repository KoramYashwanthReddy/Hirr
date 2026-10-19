package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PlanChangeTiming;
import com.hyrrapp.modules.billing.entity.PlanChangeType;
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
public class PlanChangePreviewDto {

    private Long subscriptionId;
    private Long currentPlanId;
    private String currentPlanName;
    private BigDecimal currentPrice;

    private Long targetPlanId;
    private String targetPlanName;
    private BigDecimal targetPrice;

    private String currency;
    private PlanChangeType changeType;
    private PlanChangeTiming timing;

    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime effectiveDate;

    private long totalPeriodSeconds;
    private long remainingPeriodSeconds;
    private BigDecimal remainingFraction;

    private BigDecimal proratedUnusedAmount;
    private BigDecimal proratedChargeAmount;
    private BigDecimal netAmountDue;
    private BigDecimal creditAmount;

    private boolean paymentRequired;
    private LocalDateTime previewTimestamp;
}
