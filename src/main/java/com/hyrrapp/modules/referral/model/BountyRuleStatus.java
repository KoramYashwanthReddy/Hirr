package com.hyrrapp.modules.referral.model;

/**
 * Lifecycle states of a referral bounty rule (Module 12).
 */
public enum BountyRuleStatus {
    DRAFT,
    ACTIVE,
    INACTIVE,
    ARCHIVED;

    public boolean canTransitionTo(BountyRuleStatus target) {
        if (this == target) return true;
        return switch (this) {
            case DRAFT -> target == ACTIVE || target == INACTIVE || target == ARCHIVED;
            case ACTIVE -> target == INACTIVE || target == ARCHIVED;
            case INACTIVE -> target == ACTIVE || target == ARCHIVED;
            case ARCHIVED -> false; // Terminal state
        };
    }
}

