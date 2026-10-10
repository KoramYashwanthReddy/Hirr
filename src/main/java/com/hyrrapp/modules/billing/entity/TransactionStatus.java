package com.hyrrapp.modules.billing.entity;

public enum TransactionStatus {
    PENDING,
    PROCESSING,
    SUCCEEDED,
    FAILED,
    REFUNDED,
    PARTIALLY_REFUNDED,
    CANCELED
}
