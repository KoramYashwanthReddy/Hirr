package com.hyrrapp.modules.billing.dunning;

/**
 * Standardized failure classification categories for payment recovery and dunning.
 */
public enum PaymentFailureCategory {
    CONFIRMED_PAYMENT_DECLINED,
    INSUFFICIENT_FUNDS,
    PAYMENT_METHOD_EXPIRED,
    PAYMENT_METHOD_REVOKED,
    CUSTOMER_ACTION_REQUIRED,
    PROVIDER_TEMPORARY_FAILURE,
    PROVIDER_RATE_LIMITED,
    UNKNOWN_PAYMENT_OUTCOME,
    PAYMENT_VERIFICATION_FAILED,
    INTERNAL_PROCESSING_FAILURE,
    PERMANENTLY_UNRECOVERABLE,
    OTHER_PROVIDER_FAILURE;

    public boolean isRetryable() {
        return switch (this) {
            case CONFIRMED_PAYMENT_DECLINED,
                 INSUFFICIENT_FUNDS,
                 PROVIDER_TEMPORARY_FAILURE,
                 PROVIDER_RATE_LIMITED -> true;
            default -> false;
        };
    }

    public boolean isCustomerActionRequired() {
        return switch (this) {
            case CUSTOMER_ACTION_REQUIRED,
                 PAYMENT_METHOD_EXPIRED,
                 PAYMENT_METHOD_REVOKED -> true;
            default -> false;
        };
    }

    public boolean isUnknownOutcome() {
        return this == UNKNOWN_PAYMENT_OUTCOME;
    }
}
