package com.hyrrapp.notification.decision;

/**
 * Module 31: Canonical outcomes for notification relevance, delivery prioritization,
 * and channel selection decisions.
 */
public enum NotificationDecisionOutcome {

    /**
     * Relevant, priority assigned, and at least one channel selected for immediate delivery.
     */
    ELIGIBLE_IMMEDIATE,

    /**
     * Relevant, but all eligible delivery channels are deferred (e.g. active recipient quiet hours window).
     */
    ELIGIBLE_DEFERRED,

    /**
     * Relevant, but routed to a periodic digest rather than immediate dispatch.
     */
    ELIGIBLE_DIGEST,

    /**
     * Relevant with partial channel selection: at least one channel is selected immediately,
     * while other requested channels are excluded, suppressed, or deferred.
     */
    PARTIALLY_ELIGIBLE,

    /**
     * Relevant, but suppressed by authoritative policy, recipient consent withdrawal, or suppression list.
     */
    SUPPRESSED,

    /**
     * Rejected due to mandatory security violation (cross-tenant boundary, invalid recipient, unauthenticated).
     */
    REJECTED,

    /**
     * Ineligible for delivery because no supported or entitled delivery channels are available.
     */
    INELIGIBLE,

    /**
     * Transient dependency outage requiring explicit fail-closed or safe fallback behavior.
     */
    TEMPORARILY_INDETERMINATE
}

