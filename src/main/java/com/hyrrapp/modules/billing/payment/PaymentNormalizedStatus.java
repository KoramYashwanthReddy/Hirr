package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.TransactionStatus;

/**
 * Normalized payment statuses across external payment providers.
 * Decouples internal state transitions from provider-specific status strings.
 */
public enum PaymentNormalizedStatus {
    CREATED,
    ORDER_PENDING,
    REQUIRES_CUSTOMER_ACTION,
    PENDING,
    AUTHORIZED,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    EXPIRED,
    REFUND_PENDING,
    PARTIALLY_REFUNDED,
    REFUNDED;

    public TransactionStatus toTransactionStatus() {
        return switch (this) {
            case SUCCEEDED -> TransactionStatus.SUCCEEDED;
            case FAILED -> TransactionStatus.FAILED;
            case CANCELLED, EXPIRED -> TransactionStatus.CANCELED;
            case REFUNDED -> TransactionStatus.REFUNDED;
            case PARTIALLY_REFUNDED -> TransactionStatus.PARTIALLY_REFUNDED;
            case AUTHORIZED, REQUIRES_CUSTOMER_ACTION -> TransactionStatus.PROCESSING;
            default -> TransactionStatus.PENDING;
        };
    }

    public static PaymentNormalizedStatus fromTransactionStatus(TransactionStatus status) {
        if (status == null) return PENDING;
        return switch (status) {
            case SUCCEEDED -> SUCCEEDED;
            case FAILED -> FAILED;
            case CANCELED -> CANCELLED;
            case REFUNDED -> REFUNDED;
            case PARTIALLY_REFUNDED -> PARTIALLY_REFUNDED;
            case PROCESSING -> AUTHORIZED;
            default -> PENDING;
        };
    }

    public static PaymentNormalizedStatus fromTransaction(com.hyrrapp.modules.billing.entity.PaymentTransactionEntity tx) {
        if (tx == null) return PENDING;
        if (tx.getStatus() == TransactionStatus.PENDING && tx.getProviderOrderId() != null) {
            return ORDER_PENDING;
        }
        return fromTransactionStatus(tx.getStatus());
    }
}
