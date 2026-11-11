package com.hyrrapp.modules.referral.credits.enums;

/**
 * Authoritative lifecycle states for a Hirr Credits wallet (Module 60 Section 6).
 */
public enum HirrCreditWalletStatus {
    ACTIVE,
    SUSPENDED,
    CLOSED;

    /**
     * Validates whether a wallet in the current status can transition to the target status.
     * CLOSED is terminal; idempotent same-state transitions are permitted.
     */
    public boolean canTransitionTo(HirrCreditWalletStatus target) {
        if (target == null) {
            return false;
        }
        if (this == target) {
            return true;
        }
        return switch (this) {
            case ACTIVE -> target == SUSPENDED || target == CLOSED;
            case SUSPENDED -> target == ACTIVE || target == CLOSED;
            case CLOSED -> false;
        };
    }

    /**
     * Only ACTIVE wallets may participate in credit issuance, reservation, or redemption.
     */
    public boolean canParticipateInCreditOperations() {
        return this == ACTIVE;
    }

    /**
     * All wallet statuses (including SUSPENDED and CLOSED) preserve historical transaction
     * references and allow authorized read-only inspection and financial reconciliation.
     */
    public boolean allowsReadOnlyInspectionAndReconciliation() {
        return true;
    }
}

