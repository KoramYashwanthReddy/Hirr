package com.hyrrapp.notification.entity;

/**
 * Module 17: Explicit deterministic outcomes produced by NotificationPolicyService evaluation.
 * Restrictiveness rank is used for deterministic tie-breaking when equal-precedence policies conflict.
 */
public enum PolicyDecisionOutcome {
    ALLOW(1, true),
    DEFER(2, false),
    SUPPRESS(3, false),
    REJECT(4, false);

    private final int restrictivenessRank;
    private final boolean dispatchPermitted;

    PolicyDecisionOutcome(int restrictivenessRank, boolean dispatchPermitted) {
        this.restrictivenessRank = restrictivenessRank;
        this.dispatchPermitted = dispatchPermitted;
    }

    public int getRestrictivenessRank() {
        return restrictivenessRank;
    }

    public boolean isDispatchPermitted() {
        return dispatchPermitted;
    }
}

