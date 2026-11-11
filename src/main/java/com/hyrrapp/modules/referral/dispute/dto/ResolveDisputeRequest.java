package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentType;
import com.hyrrapp.modules.referral.dispute.enums.DisputeResolutionOutcome;
import jakarta.validation.constraints.NotBlank;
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
public class ResolveDisputeRequest {

    @NotNull(message = "Resolution outcome is required")
    private DisputeResolutionOutcome outcome;

    @NotBlank(message = "Resolution rationale is required")
    private String rationale;

    private boolean adjustmentRequired;

    private CreditAdjustmentType proposedAdjustmentType;

    private BigDecimal proposedCreditDelta;

    private Boolean increaseBalance;

    private String targetWalletReference;
}

