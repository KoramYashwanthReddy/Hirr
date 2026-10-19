package com.hyrrapp.modules.user.entity;

public enum DeletionRequestStatus {
    PENDING_VERIFICATION,
    BLOCKED_DEPENDENCY,
    SCHEDULED,
    PROCESSING,
    COMPLETED,
    CANCELLED,
    REJECTED
}
