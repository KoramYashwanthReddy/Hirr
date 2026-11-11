package com.hyrrapp.modules.referral.credits.dto;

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
public class UpdateCreditPricingPolicyDraftRequest {

    private String featureName;
    private String applicablePlanCode;
    private BigDecimal creditsRequired;
    private Integer minQuantity;
    private Integer maxQuantity;
    private BigDecimal promotionalDiscountPercentage;
    private BigDecimal promotionalDiscountCredits;
    private Boolean allowZeroCreditPromotional;
    private Boolean platformWideRestriction;
    private Boolean redemptionBlocked;
    private Boolean allowCompanyOverride;
    private Integer priorityPrecedence;
    private Integer entitlementQuantity;
    private Integer entitlementDurationDays;
    private Integer maxRedemptionsPerPeriod;
    private Boolean requiresReservation;
    private Integer reservationTtlMinutes;
    private Boolean honorReservedPriceVersion;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String activationConditionsJson;
}

