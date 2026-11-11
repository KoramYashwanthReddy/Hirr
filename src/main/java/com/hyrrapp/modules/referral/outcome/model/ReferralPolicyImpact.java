package com.hyrrapp.modules.referral.outcome.model;

/**
 * Consequence of a recruitment outcome on downstream referral eligibility (Module 35).
 */
public enum ReferralPolicyImpact {
    NONE,
    TERMINATED,
    REQUIRES_REVIEW,
    REWARD_REVOKED,
    RETENTION_MET,
    RETENTION_FAILED_REVIEW_REQUESTED,
    PRESERVED
}

