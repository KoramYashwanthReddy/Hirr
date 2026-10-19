package com.hyrrapp.modules.company.entity;

/**
 * Enterprise failure taxonomy distinguishing recoverable transient errors from permanent errors.
 */
public enum VerificationJobFailureCategory {
    TRANSIENT_NETWORK(true),
    TRANSIENT_DATABASE(true),
    TRANSIENT_RATE_LIMIT(true),
    TRANSIENT_TIMEOUT(true),
    PERMANENT_VALIDATION(false),
    PERMANENT_AUTHORIZATION(false),
    PERMANENT_BUSINESS_RULE(false),
    FATAL_SYSTEM(false);

    private final boolean recoverable;

    VerificationJobFailureCategory(boolean recoverable) {
        this.recoverable = recoverable;
    }

    public boolean isRecoverable() {
        return recoverable;
    }
}
