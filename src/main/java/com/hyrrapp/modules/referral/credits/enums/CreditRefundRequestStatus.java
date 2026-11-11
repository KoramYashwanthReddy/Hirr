package com.hyrrapp.modules.referral.credits.enums;

/**
 * Lifecycle states for a credit refund, cancellation adjustment, or award reversal request (Module 71).
 */
public enum CreditRefundRequestStatus {
    REQUESTED,
    ELIGIBILITY_CHECKED,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    PROCESSING,
    COMPLETED,
    PARTIALLY_COMPLETED,
    FAILED,
    MANUAL_REVIEW_REQUIRED;

    public boolean isTerminal() {
        return this == COMPLETED || this == PARTIALLY_COMPLETED || this == REJECTED;
    }
}

