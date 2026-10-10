package com.hyrrapp.modules.billing.entity;

public enum RefundStatus {
    REQUESTED,
    PENDING_APPROVAL,
    PROCESSING,
    SUCCEEDED,
    FAILED,
    CANCELLED
}
