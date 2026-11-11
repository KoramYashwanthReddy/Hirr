package com.hyrrapp.modules.referral.credits.enums;

/**
 * Approved HirrApp platform features eligible for Hirr Credits redemption (Module 56 Sections 10–12).
 */
public enum RedeemableFeatureType {
    SUBSCRIPTION_PLAN(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    COMPANY_SUBSCRIPTION_PLAN(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, true),
    ADD_ON_ENTITLEMENT(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    COMPANY_ADD_ON_ENTITLEMENT(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, true),
    RESUME_PARSING_QUOTA(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    RESUME_INTELLIGENCE_INSIGHTS(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    PROFILE_ENRICHMENT(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    JOB_CAMPAIGN_FEATURE(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, true),
    FEATURED_JOB_LISTING(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, true),
    SUBSCRIPTION_UPGRADE(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    SUBSCRIPTION_RENEWAL(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    CANDIDATE_BOOST(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, true),
    RECRUITMENT_CAMPAIGN_PROMOTION(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, true);

    private final HirrCreditAccountType defaultAllowedAccountType;
    private final boolean requiresReservationBeforeActivation;

    RedeemableFeatureType(HirrCreditAccountType defaultAllowedAccountType, boolean requiresReservationBeforeActivation) {
        this.defaultAllowedAccountType = defaultAllowedAccountType;
        this.requiresReservationBeforeActivation = requiresReservationBeforeActivation;
    }

    public HirrCreditAccountType getDefaultAllowedAccountType() {
        return defaultAllowedAccountType;
    }

    public boolean isRequiresReservationBeforeActivation() {
        return requiresReservationBeforeActivation;
    }
}

