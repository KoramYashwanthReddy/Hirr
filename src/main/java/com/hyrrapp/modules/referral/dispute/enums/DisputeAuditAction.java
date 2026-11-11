package com.hyrrapp.modules.referral.dispute.enums;

/**
 * Immutable audit actions logged during referral dispute and adjustment handling (Module 87).
 */
public enum DisputeAuditAction {
    DISPUTE_SUBMITTED,
    ASSIGNED,
    UNASSIGNED,
    STATUS_CHANGED,
    INFORMATION_REQUESTED,
    INFORMATION_PROVIDED,
    ESCALATED,
    RESOLVED,
    REJECTED,
    REOPENED,
    WITHDRAWN,
    CLOSED,
    ADJUSTMENT_REQUESTED,
    ADJUSTMENT_AUTHORIZED,
    ADJUSTMENT_EXECUTED,
    ADJUSTMENT_FAILED,
    ADJUSTMENT_CANCELLED
}

