package com.hyrrapp.modules.referral.credits.enums;

/**
 * Explicit workflow lifecycle states for subscription plan credit redemptions (Module 66 Section 3).
 */
public enum SubscriptionRedemptionStatus {
    REQUESTED,
    VALIDATING,
    CREDITS_RESERVED,
    ACTIVATION_PENDING,
    COMPLETED,
    FAILED,
    CANCELLED,
    COMPENSATION_PENDING,
    COMPENSATED;

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED || this == COMPENSATED;
    }

    public boolean canTransitionTo(SubscriptionRedemptionStatus target) {
        if (target == null || this == target) {
            return true;
        }
        return switch (this) {
            case REQUESTED -> target == VALIDATING || target == CREDITS_RESERVED || target == FAILED || target == CANCELLED;
            case VALIDATING -> target == CREDITS_RESERVED || target == FAILED || target == CANCELLED;
            case CREDITS_RESERVED -> target == ACTIVATION_PENDING || target == COMPLETED || target == FAILED
                    || target == CANCELLED || target == COMPENSATION_PENDING;
            case ACTIVATION_PENDING -> target == COMPLETED || target == FAILED || target == COMPENSATION_PENDING;
            case FAILED -> target == CREDITS_RESERVED || target == ACTIVATION_PENDING || target == COMPLETED || target == CANCELLED;
            case COMPENSATION_PENDING -> target == COMPENSATED || target == COMPLETED;
            case COMPLETED, CANCELLED, COMPENSATED -> false;
        };
    }
}

