package com.hyrrapp.notification.featureflag;

/**
 * Module 43: Feature Flag Categories.
 */
public enum FeatureFlagCategory {
    /**
     * Release flag for progressive delivery of new capabilities.
     */
    RELEASE,

    /**
     * Operational kill switch for rapid disablement of non-critical features.
     */
    OPERATIONAL_KILL_SWITCH,

    /**
     * Feature targeted to specific pilot or enterprise tenants.
     */
    TENANT_TARGETED,

    /**
     * Deterministic cohort percentage-based gradual rollout.
     */
    PERCENTAGE_ROLLOUT
}

