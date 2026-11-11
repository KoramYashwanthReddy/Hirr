package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RecruitmentCreditFeatureOperationType;
import com.hyrrapp.modules.referral.credits.enums.RecruitmentFeatureBillingMode;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Preview and eligibility decision response for a recruitment feature activation or credit consumption (Module 69).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentFeatureCreditPreviewDto {

    private boolean eligible;
    private String decisionCode;

    private RecruitmentCreditFeatureOperationType operationType;
    private String operationDisplayName;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private String promotionTier;

    private Long companyId;
    private Long ownerUserId;
    private HirrCreditAccountType accountType;

    private Long targetJobId;
    private String targetJobTitle;
    private String targetJobStatus;
    private boolean jobCurrentlyFeatured;
    private Long existingPromotionId;
    private LocalDateTime existingPromotionExpiresAt;
    private boolean willExtendExistingPromotion;

    private Long targetCampaignId;
    private String targetCampaignCode;
    private String targetCampaignName;
    private String targetCampaignStatus;

    private RecruitmentFeatureBillingMode billingMode;
    private boolean includedInSubscriptionEntitlement;
    private boolean coveredByAddonEntitlement;
    private boolean requiresCreditPayment;

    private String subscriptionPlanCode;
    private Integer maxSubscriptionPromotionsAllowed;
    private Integer remainingSubscriptionPromotionSlots;
    private Integer availableAddonUnits;

    private Integer requestedQuantity;
    private Integer grantedDurationDays;
    private Integer priorityBoostDelta;

    private String walletReference;
    private BigDecimal availableCredits;
    private BigDecimal unitCreditPrice;
    private BigDecimal discountCreditAmount;
    private BigDecimal creditsRequired;
    private BigDecimal projectedAvailableCreditsAfter;

    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;
    private String pricingScopeResolved;
    private LocalDateTime quoteExpiresAt;

    private LocalDateTime projectedEffectiveFrom;
    private LocalDateTime projectedExpiresAt;
    private List<String> violations;
}

