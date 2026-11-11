package com.hyrrapp.modules.referral.credits.enums;

/**
 * Configurable credit expiration policy categories (Module 56 Section 13).
 */
public enum CreditExpirationPolicyType {
    DAYS_FROM_AVAILABILITY,
    DAYS_FROM_ISSUANCE,
    CAMPAIGN_SPECIFIC_WINDOW,
    PROMOTIONAL_SHORT_WINDOW,
    NON_EXPIRING_APPROVED
}

