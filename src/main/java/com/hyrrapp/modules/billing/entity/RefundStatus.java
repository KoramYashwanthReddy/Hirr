package com.hyrrapp.modules.billing.entity;

public enum RefundStatus {
    REQUESTED,
    ELIGIBILITY_CHECKED,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    SUBMISSION_PENDING,
    SUBMITTED,
    PROCESSING,
    SUCCEEDED,
    FAILED,
    REQUIRES_RECONCILIATION,
    CANCELLED
}
