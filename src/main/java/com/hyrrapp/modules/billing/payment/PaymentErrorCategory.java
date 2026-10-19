package com.hyrrapp.modules.billing.payment;

/**
 * Standardized error categories for normalized payment provider exception mapping.
 */
public enum PaymentErrorCategory {
    INVALID_CONFIGURATION,
    AUTHENTICATION_FAILED,
    PROVIDER_UNAVAILABLE,
    RATE_LIMIT_EXCEEDED,
    TIMEOUT,
    INVALID_REQUEST,
    MALFORMED_RESPONSE,
    UNSUPPORTED_OPERATION,
    STATUS_UNKNOWN,
    PAYMENT_DECLINED,
    SIGNATURE_VERIFICATION_FAILED
}
