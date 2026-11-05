package com.hyrrapp.modules.billing.security.verification;

/**
 * Normalized outcomes for payment cryptographic verification and fail-closed security evaluations.
 */
public enum PaymentVerificationOutcome {
    /**
     * Cryptographic signature and server-side payment evidence completely verified.
     */
    VERIFIED_SUCCESS,

    /**
     * Constant-time HMAC or cryptographic signature verification failed.
     */
    INVALID_SIGNATURE,

    /**
     * Authoritative provider amount does not match internal transaction/checkout snapshot amount.
     */
    AMOUNT_MISMATCH,

    /**
     * Authoritative provider currency does not match internal expected currency.
     */
    CURRENCY_MISMATCH,

    /**
     * Provider order ID does not match transaction or checkout record.
     */
    ORDER_MISMATCH,

    /**
     * Provider payment ID is missing, malformed, or associated with another transaction.
     */
    PAYMENT_ID_MISMATCH,

    /**
     * Cross-tenant or billing account mismatch detected (IDOR defense).
     */
    ACCOUNT_MISMATCH,

    /**
     * Referenced internal transaction or checkout session could not be resolved.
     */
    TRANSACTION_NOT_FOUND,

    /**
     * Provider cryptographic credentials/secret missing or unconfigured (fail-closed).
     */
    FAIL_CLOSED_MISSING_SECRET,

    /**
     * Provider reports transaction in PENDING, AUTHORIZED, or unknown non-settled state.
     */
    PROVIDER_STATUS_UNRESOLVED,

    /**
     * Provider remote API is unreachable or returned HTTP error.
     */
    PROVIDER_UNAVAILABLE,

    /**
     * Transaction was already cryptographically verified and finalized (safe replay).
     */
    ALREADY_PROCESSED,

    /**
     * Transaction or checkout session is in an invalid/terminal state for verification (e.g. FAILED, CANCELLED, REFUNDED).
     */
    INVALID_STATE_TRANSITION,

    /**
     * Zero-cost checkout (100% coupon discount or zero net proration) explicitly authorized.
     */
    ZERO_COST_VERIFIED;

    public boolean isSuccessful() {
        return this == VERIFIED_SUCCESS || this == ALREADY_PROCESSED || this == ZERO_COST_VERIFIED;
    }
}
