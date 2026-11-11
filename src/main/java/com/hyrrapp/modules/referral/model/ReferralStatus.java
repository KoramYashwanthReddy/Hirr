package com.hyrrapp.modules.referral.model;

/**
 * High-level referral domain lifecycle status.
 * Note: Fine-grained multi-stage state machine transitions belong to Module 31.
 */
public enum ReferralStatus {
    SUBMITTED,
    UNDER_REVIEW,
    ACCEPTED,
    DISQUALIFIED,
    EXPIRED,
    ARCHIVED
}

