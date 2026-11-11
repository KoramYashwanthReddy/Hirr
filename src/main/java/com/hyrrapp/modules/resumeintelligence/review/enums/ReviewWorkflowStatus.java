package com.hyrrapp.modules.resumeintelligence.review.enums;

public enum ReviewWorkflowStatus {
    PENDING_REVIEW,
    IN_REVIEW,
    DRAFT_SAVED,
    SUBMITTED,
    CHANGES_REQUESTED,
    APPROVED,
    REJECTED,
    SUPERSEDED;

    public boolean canBeEdited() {
        return this == PENDING_REVIEW || this == IN_REVIEW || this == DRAFT_SAVED || this == CHANGES_REQUESTED;
    }

    public boolean canBeSubmitted() {
        return this == PENDING_REVIEW || this == IN_REVIEW || this == DRAFT_SAVED || this == CHANGES_REQUESTED;
    }

    public boolean canBeApproved() {
        return this == SUBMITTED || this == PENDING_REVIEW || this == IN_REVIEW || this == DRAFT_SAVED;
    }

    public boolean isTerminal() {
        return this == APPROVED || this == REJECTED || this == SUPERSEDED;
    }

    public boolean isValidTransition(ReviewWorkflowStatus target) {
        if (target == null) return false;
        if (this == target) return true; // Idempotent same-state

        return switch (this) {
            case PENDING_REVIEW -> target == IN_REVIEW || target == DRAFT_SAVED || target == SUBMITTED || target == APPROVED || target == SUPERSEDED;
            case IN_REVIEW -> target == DRAFT_SAVED || target == SUBMITTED || target == APPROVED || target == SUPERSEDED;
            case DRAFT_SAVED -> target == IN_REVIEW || target == SUBMITTED || target == APPROVED || target == SUPERSEDED;
            case SUBMITTED -> target == APPROVED || target == CHANGES_REQUESTED || target == REJECTED || target == SUPERSEDED;
            case CHANGES_REQUESTED -> target == IN_REVIEW || target == DRAFT_SAVED || target == SUBMITTED || target == SUPERSEDED;
            case APPROVED -> target == SUPERSEDED; // Approved records can only be superseded by newer versions
            case REJECTED -> target == SUPERSEDED;
            case SUPERSEDED -> false; // Terminal historical state
        };
    }
}

