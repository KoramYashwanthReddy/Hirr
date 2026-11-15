package com.hyrrapp.modules.jobs.postlaunch.enums;

import java.util.Set;

/**
 * Validated lifecycle state for Continuous Improvement Proposals.
 */
public enum ProposalStatus {
    DRAFT,
    SUBMITTED,
    UNDER_REVIEW,
    APPROVED,
    REJECTED,
    DEFERRED,
    IN_PROGRESS,
    IMPLEMENTED,
    VALIDATION_PENDING,
    COMPLETED;

    /**
     * Determines whether transitioning to target status is valid.
     */
    public boolean canTransitionTo(ProposalStatus target) {
        if (this == target) return true;
        return switch (this) {
            case DRAFT -> Set.of(SUBMITTED, DEFERRED).contains(target);
            case SUBMITTED -> Set.of(UNDER_REVIEW, REJECTED, DEFERRED).contains(target);
            case UNDER_REVIEW -> Set.of(APPROVED, REJECTED, DEFERRED).contains(target);
            case APPROVED -> Set.of(IN_PROGRESS, DEFERRED).contains(target);
            case REJECTED -> Set.of(DRAFT).contains(target); // Allow revisions
            case DEFERRED -> Set.of(UNDER_REVIEW, DRAFT).contains(target);
            case IN_PROGRESS -> Set.of(IMPLEMENTED, DEFERRED).contains(target);
            case IMPLEMENTED -> Set.of(VALIDATION_PENDING, IN_PROGRESS).contains(target);
            case VALIDATION_PENDING -> Set.of(COMPLETED, IN_PROGRESS).contains(target);
            case COMPLETED -> false; // Terminal state
        };
    }
}

