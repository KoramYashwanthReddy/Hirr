package com.hyrrapp.modules.billing.renewal;

/**
 * Lifecycle states for a subscription renewal operation occurrence.
 */
public enum RenewalStatus {
    SCHEDULED,
    PROCESSING,
    PAYMENT_PENDING,
    PAYMENT_CONFIRMED,
    COMPLETED,
    FAILED_RETRYABLE,
    PAYMENT_REQUIRED,
    OUTCOME_UNKNOWN,
    RECONCILIATION_REQUIRED,
    CANCELLED,
    FAILED_FINAL
}
