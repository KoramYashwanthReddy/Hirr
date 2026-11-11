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
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalculateCreditPriceRequest {

    @NotNull(message = "Account type is required")
    private HirrCreditAccountType accountType;

    private Long ownerUserId;
    private Long companyId;

    @NotNull(message = "Feature type is required")
    private RedeemableFeatureType featureType;

    @NotBlank(message = "Feature code is required")
    private String featureCode;

    private String currentSubscriptionPlanCode;
    private Integer quantity;
    private Integer periodRedemptionCountSoFar;
    private BigDecimal availableCreditsOverride;
    private Boolean targetFeatureEligible;
    private LocalDateTime evaluationTimestamp;
    private Boolean persistDecisionQuote;
    private String idempotencyKey;
    private String correlationId;
}

