package com.hyrrapp.modules.billing.policy.enums;

/**
 * Functional categories for subscription-aware policy evaluations (Module 30).
 */
public enum PolicyCategory {
    /**
     * Determines whether a specific notification type or communication channel is eligible for delivery.
     */
    NOTIFICATION_ELIGIBILITY,

    /**
     * Determines whether a candidate, recruiter, or company is entitled to invoke a recommendation capability.
     */
    RECOMMENDATION_ELIGIBILITY,

    /**
     * Company-level policy customization or feature restriction within plan boundaries.
     */
    COMPANY_POLICY,

    /**
     * General recruitment workflow feature availability and access gatekeeping.
     */
    FEATURE_AVAILABILITY
}

