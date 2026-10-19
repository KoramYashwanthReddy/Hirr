package com.hyrrapp.modules.billing.exception.domain;

public enum SubscriptionExceptionStatus {
    DRAFT,
    PENDING_REVIEW,
    PENDING_APPROVAL,
    APPROVED,
    SCHEDULED,
    ACTIVE,
    REJECTED,
    EXPIRED,
    REVOKED,
    CANCELLED,
    FAILED;

    public boolean isDraftEditable() {
        return this == DRAFT;
    }

    public boolean isPendingDecision() {
        return this == PENDING_REVIEW || this == PENDING_APPROVAL;
    }

    public boolean canBeApproved() {
        return this == PENDING_REVIEW || this == PENDING_APPROVAL;
    }

    public boolean canBeRejected() {
        return this == PENDING_REVIEW || this == PENDING_APPROVAL;
    }

    public boolean canBeCancelled() {
        return this == DRAFT || this == PENDING_REVIEW || this == PENDING_APPROVAL;
    }

    public boolean canBeActivated() {
        return this == APPROVED || this == SCHEDULED || this == FAILED;
    }

    public boolean canBeRevoked() {
        return this == ACTIVE || this == SCHEDULED || this == APPROVED;
    }

    public boolean isTerminal() {
        return this == REJECTED || this == EXPIRED || this == REVOKED || this == CANCELLED;
    }

    public boolean isCurrentlyEffective() {
        return this == ACTIVE;
    }
}
