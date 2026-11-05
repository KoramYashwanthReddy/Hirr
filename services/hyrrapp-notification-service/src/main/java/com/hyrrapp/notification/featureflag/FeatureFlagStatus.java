package com.hyrrapp.notification.featureflag;

/**
 * Module 43: Feature Flag Lifecycle States.
 */
public enum FeatureFlagStatus {
    /**
     * Under development or planning; not evaluated.
     */
    DRAFT,

    /**
     * Actively evaluated according to configured rules.
     */
    ACTIVE,

    /**
     * Inactive globally.
     */
    DISABLED,

    /**
     * Reached review or sunset date without renewal.
     */
    EXPIRED,

    /**
     * Obsolete and scheduled for permanent cleanup.
     */
    ARCHIVED
}

