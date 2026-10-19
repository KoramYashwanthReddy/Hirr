package com.hyrrapp.modules.billing.risk;

public final class RiskSignalCode {
    public static final String PAYMENT_ATTEMPT_VELOCITY_HIGH = "PAYMENT_ATTEMPT_VELOCITY_HIGH";
    public static final String PAYMENT_ATTEMPT_VELOCITY_MEDIUM = "PAYMENT_ATTEMPT_VELOCITY_MEDIUM";
    public static final String REPEATED_PAYMENT_DECLINES = "REPEATED_PAYMENT_DECLINES";
    public static final String ORDER_AMOUNT_MISMATCH = "ORDER_AMOUNT_MISMATCH";
    public static final String CURRENCY_MISMATCH = "CURRENCY_MISMATCH";
    public static final String INVALID_CHECKOUT_REUSE = "INVALID_CHECKOUT_REUSE";
    public static final String IDEMPOTENCY_ABUSE_PATTERN = "IDEMPOTENCY_ABUSE_PATTERN";
    public static final String REFUND_VELOCITY_HIGH = "REFUND_VELOCITY_HIGH";
    public static final String DUPLICATE_REFUND_ATTEMPT = "DUPLICATE_REFUND_ATTEMPT";
    public static final String REFUND_EXCEEDS_PAYMENT = "REFUND_EXCEEDS_PAYMENT";
    public static final String UNTRUSTED_TRANSACTION_ASSOCIATION = "UNTRUSTED_TRANSACTION_ASSOCIATION";
    public static final String SUSPICIOUS_IP_BURST = "SUSPICIOUS_IP_BURST";

    private RiskSignalCode() {}
}
