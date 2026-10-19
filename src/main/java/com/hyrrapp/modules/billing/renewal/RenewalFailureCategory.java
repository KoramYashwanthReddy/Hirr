package com.hyrrapp.modules.billing.renewal;

/**
 * Standardized categorization of renewal failure reasons.
 */
public enum RenewalFailureCategory {
    INSUFFICIENT_FUNDS,
    EXPIRED_PAYMENT_METHOD,
    MANDATE_INVALID,
    CONSENT_REVOKED,
    PAYMENT_REQUIRED,
    PROVIDER_TIMEOUT,
    PROVIDER_DECLINED,
    NETWORK_ERROR,
    INTERNAL_ERROR,
    UNVERIFIED_PAYMENT,
    AMOUNT_MISMATCH,
    SUBSCRIPTION_NOT_ELIGIBLE
}
