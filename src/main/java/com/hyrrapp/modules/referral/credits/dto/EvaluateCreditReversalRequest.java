package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateCreditReversalRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @NotNull(message = "Referral submission ID is required")
    private Long referralSubmissionId;

    @NotNull(message = "Beneficiary user ID is required")
    private Long beneficiaryUserId;

    @NotNull(message = "Reversal reason is required")
    private CreditReversalReasonType reversalReason;

    @NotNull(message = "Current reward state is required")
    private CreditRewardLifecycleState currentRewardState;

    @NotNull(message = "Original reward credit quantity is required")
    private BigDecimal originalCreditQuantity;

    private BigDecimal currentAvailableCredits;
    private BigDecimal alreadyRedeemedCredits;
    private BigDecimal alreadyExpiredCredits;
    private Boolean allowNegativeBalancePolicy;
    private Boolean duplicateReversalEvent;
    private String evidenceReference;
    private String idempotencyKey;
}

