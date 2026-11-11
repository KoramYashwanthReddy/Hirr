package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReversalDisposition;
import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditReversalDecisionDto {
    private CreditReversalDisposition disposition;
    private CreditRewardLifecycleState nextRewardState;
    private CreditReversalReasonType reversalReason;
    private BigDecimal creditsReversedImmediately;
    private BigDecimal unrecoveredRedeemedCredits;
    private BigDecimal projectedAvailableBalance;
    private boolean accountRecoveryRestrictionApplied;
    private boolean accountFrozenForFraud;
    private boolean companyMonetaryEscrowReversalRequired;
    private String rationale;
}

