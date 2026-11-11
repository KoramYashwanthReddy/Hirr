package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RecruitmentCreditFeatureOperationType;
import com.hyrrapp.modules.referral.credits.enums.RecruitmentFeatureBillingMode;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Represents a recruitment feature option available for included entitlement or Hirr Credits redemption (Module 69).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EligibleRecruitmentCreditFeatureDto {

    private RecruitmentCreditFeatureOperationType operationType;
    private String operationDisplayName;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private String promotionTier;
    private Integer defaultDurationDays;
    private Integer defaultPriorityBoostDelta;
    private boolean requiresTargetJob;
    private boolean requiresTargetCampaign;

    private HirrCreditAccountType requiredAccountType;
    private RecruitmentFeatureBillingMode recommendedBillingMode;
    private boolean includedInSubscriptionEntitlement;
    private boolean coveredByAddonEntitlement;
    private boolean creditRedemptionEnabled;
    private boolean eligibleForTarget;

    private Integer remainingSubscriptionPromotionSlots;
    private Integer availableAddonUnits;
    private BigDecimal unitCreditsRequired;
    private BigDecimal discountCredits;
    private BigDecimal availableCreditsInWallet;
    private boolean sufficientCredits;

    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private List<String> ineligibilityReasons;
}

