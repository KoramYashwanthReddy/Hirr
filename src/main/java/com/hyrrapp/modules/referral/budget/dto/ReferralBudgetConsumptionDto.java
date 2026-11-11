package com.hyrrapp.modules.referral.budget.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralBudgetConsumptionDto {

    private Long id;
    private String consumptionReference;
    private Long reservationId;
    private String reservationReference;
    private Long budgetId;
    private Long companyId;
    private Long campaignId;
    private String rewardObligationReference;
    private BigDecimal consumedAmount;
    private BigDecimal amountConsumed;
    private String currency;
    private String payoutReference;
    private Boolean isPartial;
    private BigDecimal remainingReservedAfter;
    private BigDecimal remainingReservedAmount;
    private String idempotencyKey;
    private String notes;
    private String consumptionReason;
    private Long consumedByUserId;
    private LocalDateTime createdAt;
}

