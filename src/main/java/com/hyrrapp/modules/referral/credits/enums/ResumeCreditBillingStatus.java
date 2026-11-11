package com.hyrrapp.modules.referral.credits.enums;

/**
 * Authoritative billing and settlement status for a resume intelligence operation (Module 68).
 */
public enum ResumeCreditBillingStatus {
    QUOTA_RESERVED,
    QUOTA_CONSUMED,
    ADDON_ENTITLEMENT_CONSUMED,
    CREDITS_RESERVED,
    CREDITS_CONSUMED,
    RESERVATION_RELEASED,
    CREDITS_REVERSED,
    FAILED,
    RECONCILIATION_REQUIRED
}

