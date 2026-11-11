package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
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
public class CreditRedemptionPricingPolicyDto {
    private Long id;
    private String pricingReference;
    private String policyCode;
    private Integer policyVersion;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private String featureName;
    private HirrCreditAccountType allowedAccountType;
    private String applicablePlanCode;
    private BigDecimal creditsRequired;
    private Integer entitlementQuantity;
    private Integer entitlementDurationDays;
    private Integer maxRedemptionsPerPeriod;
    private Boolean requiresReservation;
    private Integer reservationTtlMinutes;
    private Boolean honorReservedPriceVersion;
    private CreditPolicyStatus status;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String activationConditionsJson;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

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
    private Integer rollbackFromVersion;
    private Integer supersededByVersion;
    private Long publishedByUserId;
    private LocalDateTime publishedAt;
}

