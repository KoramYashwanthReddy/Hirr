package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.entity.PlanChangeTiming;
import com.hyrrapp.modules.billing.entity.PlanChangeType;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Value
@Builder
public class ProrationCalculationResult {

    PlanChangeType changeType;
    PlanChangeTiming timing;

    LocalDateTime currentPeriodStart;
    LocalDateTime currentPeriodEnd;
    LocalDateTime effectiveDate;

    long totalPeriodSeconds;
    long remainingPeriodSeconds;
    BigDecimal remainingFraction;

    BigDecimal currentPlanPrice;
    BigDecimal targetPlanPrice;
    String currency;

    BigDecimal proratedUnusedAmount;
    BigDecimal proratedChargeAmount;
    BigDecimal netAmountDue;
    BigDecimal creditAmount;

    boolean paymentRequired;
}
