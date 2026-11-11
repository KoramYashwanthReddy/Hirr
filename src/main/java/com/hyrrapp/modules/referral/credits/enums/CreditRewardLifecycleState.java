package com.hyrrapp.modules.referral.credits.enums;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Authoritative Hirr Credits reward lifecycle state machine (Module 56 Section 7).
 */
public enum CreditRewardLifecycleState {
    ELIGIBLE,
    PENDING,
    SUSPENDED_FRAUD_REVIEW,
    APPROVED,
    AVAILABLE,
    RESERVED,
    REDEEMED,
    EXPIRED,
    CANCELLED,
    REVERSED;

    private static final Map<CreditRewardLifecycleState, Set<CreditRewardLifecycleState>> ALLOWED_TRANSITIONS =
            new EnumMap<>(CreditRewardLifecycleState.class);

    static {
        ALLOWED_TRANSITIONS.put(ELIGIBLE, EnumSet.of(PENDING, APPROVED, AVAILABLE, SUSPENDED_FRAUD_REVIEW, CANCELLED));
        ALLOWED_TRANSITIONS.put(PENDING, EnumSet.of(APPROVED, AVAILABLE, SUSPENDED_FRAUD_REVIEW, CANCELLED));
        ALLOWED_TRANSITIONS.put(SUSPENDED_FRAUD_REVIEW, EnumSet.of(PENDING, APPROVED, AVAILABLE, CANCELLED, REVERSED));
        ALLOWED_TRANSITIONS.put(APPROVED, EnumSet.of(AVAILABLE, SUSPENDED_FRAUD_REVIEW, CANCELLED));
        ALLOWED_TRANSITIONS.put(AVAILABLE, EnumSet.of(RESERVED, EXPIRED, REVERSED, SUSPENDED_FRAUD_REVIEW));
        ALLOWED_TRANSITIONS.put(RESERVED, EnumSet.of(REDEEMED, AVAILABLE, EXPIRED));
        ALLOWED_TRANSITIONS.put(REDEEMED, EnumSet.of(REVERSED, AVAILABLE));
        ALLOWED_TRANSITIONS.put(EXPIRED, EnumSet.noneOf(CreditRewardLifecycleState.class));
        ALLOWED_TRANSITIONS.put(CANCELLED, EnumSet.noneOf(CreditRewardLifecycleState.class));
        ALLOWED_TRANSITIONS.put(REVERSED, EnumSet.noneOf(CreditRewardLifecycleState.class));
    }

    public boolean canTransitionTo(CreditRewardLifecycleState target) {
        if (target == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(this, EnumSet.noneOf(CreditRewardLifecycleState.class)).contains(target);
    }

    public boolean isTerminal() {
        return this == EXPIRED || this == CANCELLED || this == REVERSED;
    }
}

