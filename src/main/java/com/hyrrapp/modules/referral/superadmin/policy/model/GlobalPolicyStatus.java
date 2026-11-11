package com.hyrrapp.modules.referral.superadmin.policy.model;

/**
 * Lifecycle state machine for versioned global referral policies (Module 84).
 */
public enum GlobalPolicyStatus {
    DRAFT,
    SCHEDULED,
    ACTIVE,
    SUPERSEDED,
    RETIRED;

    public boolean canTransitionTo(GlobalPolicyStatus next) {
        if (next == null || this == next) {
            return true;
        }
        return switch (this) {
            case DRAFT -> next == SCHEDULED || next == ACTIVE || next == RETIRED;
            case SCHEDULED -> next == ACTIVE || next == DRAFT || next == RETIRED;
            case ACTIVE -> next == SUPERSEDED || next == RETIRED;
            case SUPERSEDED -> next == RETIRED;
            case RETIRED -> false; // Terminal state
        };
    }
}

