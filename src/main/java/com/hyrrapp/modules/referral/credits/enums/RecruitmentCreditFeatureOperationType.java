package com.hyrrapp.modules.referral.credits.enums;

import com.hyrrapp.modules.jobs.enums.JobPromotionTier;
import lombok.Getter;

/**
 * Supported Recruitment & Job Campaign Credit Consumption Operation Types (Module 69).
 * Maps each recruitment action to its authoritative Module 65 RedeemableFeatureType,
 * default feature code, promotion tier (if applicable), and default duration/priority boost.
 */
@Getter
public enum RecruitmentCreditFeatureOperationType {

    FEATURED_JOB_LISTING(
            RedeemableFeatureType.FEATURED_JOB_LISTING,
            "FEATURED_JOB_LISTING_14D",
            "Featured Job Listing",
            JobPromotionTier.FEATURED,
            14,
            0,
            true,
            false
    ),

    URGENT_HIRING_JOB_PROMOTION(
            RedeemableFeatureType.JOB_CAMPAIGN_FEATURE,
            "URGENT_HIRING_PROMOTION_14D",
            "Urgent Hiring Job Promotion",
            JobPromotionTier.URGENT_HIRING,
            14,
            0,
            true,
            false
    ),

    HIGHLIGHTED_JOB_PROMOTION(
            RedeemableFeatureType.JOB_CAMPAIGN_FEATURE,
            "HIGHLIGHTED_JOB_PROMOTION_14D",
            "Highlighted Job Listing Boost",
            JobPromotionTier.HIGHLIGHTED,
            14,
            0,
            true,
            false
    ),

    EXTEND_FEATURED_JOB_DURATION(
            RedeemableFeatureType.FEATURED_JOB_LISTING,
            "FEATURED_JOB_EXTENSION_7D",
            "Extend Featured Job Listing Duration",
            JobPromotionTier.FEATURED,
            7,
            0,
            true,
            false
    ),

    RECRUITMENT_CAMPAIGN_VISIBILITY_BOOST(
            RedeemableFeatureType.RECRUITMENT_CAMPAIGN_PROMOTION,
            "RECRUITMENT_CAMPAIGN_BOOST_30D",
            "Recruitment Campaign Visibility & Priority Boost",
            null,
            30,
            100,
            false,
            true
    ),

    CAMPAIGN_JOB_PRIORITY_BOOST(
            RedeemableFeatureType.JOB_CAMPAIGN_FEATURE,
            "CAMPAIGN_JOB_PRIORITY_BOOST_14D",
            "Campaign Job Display Priority Boost",
            null,
            14,
            50,
            true,
            true
    );

    private final RedeemableFeatureType featureType;
    private final String defaultFeatureCode;
    private final String displayName;
    private final JobPromotionTier promotionTier;
    private final int defaultDurationDays;
    private final int defaultPriorityBoostDelta;
    private final boolean requiresTargetJob;
    private final boolean requiresTargetCampaign;

    RecruitmentCreditFeatureOperationType(
            RedeemableFeatureType featureType,
            String defaultFeatureCode,
            String displayName,
            JobPromotionTier promotionTier,
            int defaultDurationDays,
            int defaultPriorityBoostDelta,
            boolean requiresTargetJob,
            boolean requiresTargetCampaign
    ) {
        this.featureType = featureType;
        this.defaultFeatureCode = defaultFeatureCode;
        this.displayName = displayName;
        this.promotionTier = promotionTier;
        this.defaultDurationDays = defaultDurationDays;
        this.defaultPriorityBoostDelta = defaultPriorityBoostDelta;
        this.requiresTargetJob = requiresTargetJob;
        this.requiresTargetCampaign = requiresTargetCampaign;
    }
}

