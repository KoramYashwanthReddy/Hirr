package com.hyrrapp.modules.referral.model;

/**
 * Implementation and dependency readiness of the 89 approved referral modules.
 */
public enum ReferralModuleReadinessStatus {
    COMPLETED,
    READY,
    IN_PROGRESS,
    BLOCKED_BY_DEPENDENCY,
    PLANNED
}

