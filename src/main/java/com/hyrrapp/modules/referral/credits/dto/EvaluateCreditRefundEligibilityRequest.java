package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditAdjustmentCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.SpentCreditReversalPolicyMode;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateCreditRefundEligibilityRequest {

    @NotNull(message = "adjustmentCategory is required")
    private CreditAdjustmentCategory adjustmentCategory;

    private String workflowType;

    private String originalOperationReference;

    private String originalAwardReference;

    private String originalReservationReference;

    private String originalLedgerTxReference;

    private BigDecimal requestedCreditAmount;

    private CreditReversalReasonType reasonType;

    private String policyCodeOverride;

    private SpentCreditReversalPolicyMode spentCreditReversalModeOverride;
}

