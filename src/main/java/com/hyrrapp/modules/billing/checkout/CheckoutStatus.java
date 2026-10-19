package com.hyrrapp.modules.billing.checkout;

/**
 * State machine governing the lifecycle of a secure billing checkout session.
 */
public enum CheckoutStatus {
    /** Initial session created with server-authoritative pricing snapshot */
    CREATED,

    /** Customer confirmed checkout terms, plan interval, and applied discounts */
    PRICING_CONFIRMED,

    /** Payment order created with external payment gateway; awaiting customer transaction */
    PAYMENT_PENDING,

    /** Payment submitted by customer, undergoing cryptographic verification */
    PAYMENT_PROCESSING,

    /** Payment cryptographically verified, subscription activated, invoice issued (Terminal) */
    COMPLETED,

    /** Payment failed, rejected by gateway, or invalid signature (Terminal or Retryable) */
    FAILED,

    /** Explicitly cancelled by customer before payment completion (Terminal) */
    CANCELLED,

    /** Session expired due to timeout/TTL before completion (Terminal) */
    EXPIRED;

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED || this == EXPIRED;
    }

    public boolean canInitiatePayment() {
        return this == CREATED || this == PRICING_CONFIRMED || this == PAYMENT_PENDING;
    }

    public boolean canCancel() {
        return this == CREATED || this == PRICING_CONFIRMED || this == PAYMENT_PENDING;
    }

    public boolean canRetry() {
        return this == FAILED || this == CANCELLED || this == EXPIRED;
    }
}
