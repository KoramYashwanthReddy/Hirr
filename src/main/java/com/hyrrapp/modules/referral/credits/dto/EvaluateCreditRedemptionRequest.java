package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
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
public class EvaluateCreditRedemptionRequest {

    @NotNull(message = "Account type is required")
    private HirrCreditAccountType accountType;

    private Long ownerUserId;
    private Long companyId;

    @NotNull(message = "Feature type is required")
    private RedeemableFeatureType featureType;

    @NotBlank(message = "Feature code is required")
    private String featureCode;

    private String pricingPolicyCode;
    private Integer reservedPolicyVersion;
    private BigDecimal availableCredits;
    private Boolean accountFrozenForFraud;
    private Boolean duplicateRedemptionRequest;
    private Boolean simulatedActivationFailure;
    private Boolean targetFeatureEligible;
    private String idempotencyKey;
}

