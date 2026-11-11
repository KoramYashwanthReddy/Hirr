package com.hyrrapp.modules.velocity.model;

/**
 * Types of referral-related activities subject to velocity rate limiting.
 */
public enum VelocityActivityType {
    REFERRAL_LINK_CREATE,
    REFERRAL_CLAIM_CREATE,
    REFERRAL_SUBMISSION,
    CAMPAIGN_CREATE,
    CAMPAIGN_UPDATE,
    REWARD_ELIGIBILITY_CHECK,
    REFERRAL_TOKEN_INVALID_ATTEMPT,
    REFERRAL_OPERATION_FAILURE
}

