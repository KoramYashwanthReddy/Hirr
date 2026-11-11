package com.hyrrapp.modules.referral.recovery.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecoverableBudgetDto {

    private Long companyId;
    private Long campaignId;
    private String currency;

    private BigDecimal allocatedBudget;
    private BigDecimal reservedAmount;
    private BigDecimal consumedAmount;
    private BigDecimal availableBudget;
    private BigDecimal recoveredAmount;
    private BigDecimal recoverableAmount;

    private int activeReservationCount;
    private int preservedReservationCount;
    private int eligibleReservationCount;

    private ReferralCampaignStatus campaignStatus;
    private boolean isEligibleForRecovery;
    private String ineligibilityReason;
}

