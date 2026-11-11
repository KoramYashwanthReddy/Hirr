package com.hyrrapp.modules.referral.credits.enums;

/**
 * Explicit recovery state machine for Hirr Credits redemption operations (Module 70 Section 5).
 * Enforces deterministic transitions and prevents illegal state regressions.
 */
public enum CreditRedemptionRecoveryState {
    REQUESTED,
    CREDITS_RESERVED,
    BUSINESS_ACTION_PENDING,
    BUSINESS_ACTION_COMPLETED,
    CREDITS_CONSUMED,
    RELEASE_PENDING,
    COMPENSATION_PENDING,
    RECONCILED,
    RETRY_PENDING,
    FAILED,
    MANUAL_REVIEW_REQUIRED;

    public boolean isTerminal() {
        return this == CREDITS_CONSUMED || this == RECONCILED || this == FAILED;
    }

    public boolean requiresAction() {
        return this == CREDITS_RESERVED
                || this == BUSINESS_ACTION_PENDING
                || this == BUSINESS_ACTION_COMPLETED
                || this == RELEASE_PENDING
                || this == COMPENSATION_PENDING
                || this == RETRY_PENDING
                || this == MANUAL_REVIEW_REQUIRED;
    }

    /**
     * Validates whether transitioning from the current recovery state to {@code target}
     * is permitted under Module 70 Section 5 rules.
     */
    public boolean canTransitionTo(CreditRedemptionRecoveryState target) {
        if (target == null || this == target) {
            return true;
        }
        return switch (this) {
            case REQUESTED -> target == CREDITS_RESERVED
                    || target == BUSINESS_ACTION_PENDING
                    || target == BUSINESS_ACTION_COMPLETED
                    || target == CREDITS_CONSUMED
                    || target == RECONCILED
                    || target == RETRY_PENDING
                    || target == FAILED
                    || target == MANUAL_REVIEW_REQUIRED;
            case CREDITS_RESERVED -> target == BUSINESS_ACTION_PENDING
                    || target == BUSINESS_ACTION_COMPLETED
                    || target == CREDITS_CONSUMED
                    || target == RELEASE_PENDING
                    || target == COMPENSATION_PENDING
                    || target == RECONCILED
                    || target == RETRY_PENDING
                    || target == FAILED
                    || target == MANUAL_REVIEW_REQUIRED;
            case BUSINESS_ACTION_PENDING -> target == BUSINESS_ACTION_COMPLETED
                    || target == CREDITS_CONSUMED
                    || target == RELEASE_PENDING
                    || target == COMPENSATION_PENDING
                    || target == RECONCILED
                    || target == RETRY_PENDING
                    || target == FAILED
                    || target == MANUAL_REVIEW_REQUIRED;
            case BUSINESS_ACTION_COMPLETED -> target == CREDITS_CONSUMED
                    || target == RECONCILED
                    || target == RETRY_PENDING
                    || target == MANUAL_REVIEW_REQUIRED;
            case RELEASE_PENDING -> target == RECONCILED
                    || target == FAILED
                    || target == RETRY_PENDING
                    || target == MANUAL_REVIEW_REQUIRED;
            case COMPENSATION_PENDING -> target == RECONCILED
                    || target == FAILED
                    || target == RETRY_PENDING
                    || target == MANUAL_REVIEW_REQUIRED;
            case RETRY_PENDING -> target == CREDITS_RESERVED
                    || target == BUSINESS_ACTION_PENDING
                    || target == BUSINESS_ACTION_COMPLETED
                    || target == CREDITS_CONSUMED
                    || target == RELEASE_PENDING
                    || target == COMPENSATION_PENDING
                    || target == RECONCILED
                    || target == FAILED
                    || target == MANUAL_REVIEW_REQUIRED;
            case MANUAL_REVIEW_REQUIRED -> target == RECONCILED
                    || target == CREDITS_CONSUMED
                    || target == RELEASE_PENDING
                    || target == COMPENSATION_PENDING
                    || target == FAILED;
            case FAILED -> target == RETRY_PENDING
                    || target == COMPENSATION_PENDING
                    || target == RECONCILED
                    || target == MANUAL_REVIEW_REQUIRED;
            case CREDITS_CONSUMED, RECONCILED -> target == COMPENSATION_PENDING
                    || target == MANUAL_REVIEW_REQUIRED
                    || target == RECONCILED;
        };
    }
}

