package com.hyrrapp.modules.referral.dispute.enums;

import java.util.Set;

/**
 * Formal state lifecycle of a referral dispute (Module 87).
 */
public enum DisputeStatus {
    SUBMITTED,
    UNDER_REVIEW,
    AWAITING_INFORMATION,
    ESCALATED,
    RESOLVED,
    REJECTED,
    WITHDRAWN,
    CLOSED;

    public boolean canTransitionTo(DisputeStatus target) {
        if (this == target) {
            return false;
        }
        return switch (this) {
            case SUBMITTED -> Set.of(UNDER_REVIEW, REJECTED, WITHDRAWN, CLOSED).contains(target);
            case UNDER_REVIEW -> Set.of(AWAITING_INFORMATION, ESCALATED, RESOLVED, REJECTED, WITHDRAWN, CLOSED).contains(target);
            case AWAITING_INFORMATION -> Set.of(UNDER_REVIEW, WITHDRAWN, CLOSED).contains(target);
            case ESCALATED -> Set.of(UNDER_REVIEW, RESOLVED, REJECTED, WITHDRAWN, CLOSED).contains(target);
            case RESOLVED -> Set.of(CLOSED, UNDER_REVIEW).contains(target); // Reopenable to UNDER_REVIEW
            case REJECTED -> Set.of(CLOSED, UNDER_REVIEW).contains(target); // Reopenable to UNDER_REVIEW
            case WITHDRAWN -> Set.of(CLOSED).contains(target);
            case CLOSED -> Set.of(UNDER_REVIEW).contains(target); // Reopenable with justification
        };
    }

    public boolean isTerminal() {
        return this == CLOSED;
    }

    public boolean isResolvedOrRejected() {
        return this == RESOLVED || this == REJECTED;
    }

    public boolean isUnderInvestigation() {
        return this == UNDER_REVIEW || this == AWAITING_INFORMATION || this == ESCALATED;
    }
}

