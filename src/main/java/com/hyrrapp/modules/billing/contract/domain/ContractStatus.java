package com.hyrrapp.modules.billing.contract.domain;

public enum ContractStatus {
    DRAFT,
    PENDING_REVIEW,
    PENDING_APPROVAL,
    APPROVED,
    SCHEDULED,
    ACTIVE,
    SUSPENDED,
    EXPIRED,
    TERMINATION_PENDING,
    TERMINATED,
    REJECTED,
    CANCELLED;

    public boolean isEditable() {
        return this == DRAFT;
    }

    public boolean canSubmitForReview() {
        return this == DRAFT;
    }

    public boolean canApprove() {
        return this == PENDING_REVIEW || this == PENDING_APPROVAL;
    }

    public boolean canReject() {
        return this == PENDING_REVIEW || this == PENDING_APPROVAL;
    }

    public boolean canActivate() {
        return this == APPROVED || this == SCHEDULED;
    }

    public boolean canSuspend() {
        return this == ACTIVE;
    }

    public boolean canResume() {
        return this == SUSPENDED;
    }

    public boolean canTerminate() {
        return this == ACTIVE || this == SUSPENDED || this == SCHEDULED || this == APPROVED || this == TERMINATION_PENDING;
    }

    public boolean canCancel() {
        return this == DRAFT || this == PENDING_REVIEW || this == PENDING_APPROVAL;
    }

    public boolean isEffectiveForPricing() {
        return this == ACTIVE;
    }
}
