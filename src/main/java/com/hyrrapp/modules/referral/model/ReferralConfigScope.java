package com.hyrrapp.modules.referral.model;

/**
 * Defines configuration scopes for Module 08: Referral Configuration Management & Feature Flag Framework.
 */
public enum ReferralConfigScope {
    /** Global platform-wide setting (cannot be overridden by individual companies). */
    PLATFORM,

    /** Company-specific setting or override. */
    COMPANY,

    /** Supports both a global PLATFORM default and authorized COMPANY overrides. */
    BOTH
}

