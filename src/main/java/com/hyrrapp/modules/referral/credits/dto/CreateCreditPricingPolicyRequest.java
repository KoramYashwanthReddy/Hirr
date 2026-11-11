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
public class CreateCreditPricingPolicyRequest {

    @NotBlank(message = "Policy code is required")
    private String policyCode;

    @NotNull(message = "Feature type is required")
    private RedeemableFeatureType featureType;

    @NotBlank(message = "Feature code is required")
    private String featureCode;

    @NotBlank(message = "Feature name is required")
    private String featureName;

    private HirrCreditAccountType allowedAccountType;
    private String applicablePlanCode;

    @NotNull(message = "Credits required is mandatory")
    private BigDecimal creditsRequired;

    private Integer entitlementQuantity;
    private Integer entitlementDurationDays;
    private Integer maxRedemptionsPerPeriod;
    private Boolean requiresReservation;
    private Integer reservationTtlMinutes;
    private Boolean honorReservedPriceVersion;
    private Boolean activateImmediately;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String activationConditionsJson;
    private String idempotencyKey;

    // Module 65 extensions
    private Long companyId;
    private String valuationPolicyCode;
    private Integer priorityPrecedence;
    private Integer minQuantity;
    private Integer maxQuantity;
    private BigDecimal promotionalDiscountPercentage;
    private BigDecimal promotionalDiscountCredits;
    private Boolean allowZeroCreditPromotional;
    private Boolean platformWideRestriction;
    private Boolean redemptionBlocked;
    private Boolean allowCompanyOverride;
}

