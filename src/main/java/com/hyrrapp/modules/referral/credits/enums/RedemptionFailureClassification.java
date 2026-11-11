package com.hyrrapp.modules.referral.credits.enums;

/**
 * Failure classifications determining whether an incomplete redemption operation
 * can be safely retried or must be routed to compensation / manual review (Module 70 Section 9).
 */
public enum RedemptionFailureClassification {
    TRANSIENT,
    PERMANENT_BUSINESS_RULE,
    AMBIGUOUS_STATE,
    CONCURRENCY_CONFLICT,
    EXTERNAL_DEPENDENCY_FAILURE
}

