package com.hyrrapp.modules.referral.model;

/**
 * Status indicating whether a referral meets domain criteria to be admitted into the recruitment pipeline.
 * Strictly distinct from {@link RewardEligibilityStatus}.
 */
public enum ReferralEligibilityStatus {
    ELIGIBLE,
    INELIGIBLE_SELF_REFERRAL,
    INELIGIBLE_EXISTING_CANDIDATE,
    INELIGIBLE_EXPIRED_CAMPAIGN,
    INELIGIBLE_JOB_CLOSED,
    INELIGIBLE_TERMS_UNMET
}

