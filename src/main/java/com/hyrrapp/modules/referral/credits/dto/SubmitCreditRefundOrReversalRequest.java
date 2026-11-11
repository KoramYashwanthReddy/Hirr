package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditAdjustmentCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.SpentCreditReversalPolicyMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitCreditRefundOrReversalRequest {

    @NotNull(message = "adjustmentCategory is required")
    private CreditAdjustmentCategory adjustmentCategory;

    private String workflowType;

    private String originalOperationReference;

    private String originalAwardReference;

    private String originalReservationReference;

    private String originalLedgerTxReference;

    private BigDecimal requestedCreditAmount;

    @NotNull(message = "reasonType is required")
    private CreditReversalReasonType reasonType;

    @NotBlank(message = "reasonNotes is required")
    private String reasonNotes;

    private String policyCodeOverride;

    private SpentCreditReversalPolicyMode spentCreditReversalModeOverride;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

