package com.hyrrapp.modules.referral.dispute.enums;

import java.util.Set;

/**
 * Lifecycle states of an authorized credit adjustment request (Module 87).
 * Preserves the strict separation between REQUESTED, AUTHORIZED, and EXECUTED.
 */
public enum CreditAdjustmentStatus {
    REQUESTED,
    UNDER_REVIEW,
    AUTHORIZED,
    EXECUTING,
    EXECUTED,
    FAILED,
    CANCELLED;

    public boolean canTransitionTo(CreditAdjustmentStatus target) {
        if (this == target) {
            return false;
        }
        return switch (this) {
            case REQUESTED -> Set.of(UNDER_REVIEW, AUTHORIZED, CANCELLED).contains(target);
            case UNDER_REVIEW -> Set.of(AUTHORIZED, CANCELLED).contains(target);
            case AUTHORIZED -> Set.of(EXECUTING, CANCELLED).contains(target);
            case EXECUTING -> Set.of(EXECUTED, FAILED).contains(target);
            case FAILED -> Set.of(EXECUTING, CANCELLED).contains(target); // Retry permitted
            case EXECUTED, CANCELLED -> false; // Terminal states
        };
    }

    public boolean isTerminal() {
        return this == EXECUTED || this == CANCELLED;
    }
}

