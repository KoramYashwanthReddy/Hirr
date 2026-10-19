package com.hyrrapp.modules.billing.entity;

/**
 * Lifecycle states of an effective-dated plan price record.
 */
public enum PriceStatus {
    /**
     * Currently active and applicable for new subscription orders.
     */
    ACTIVE,

    /**
     * Future-dated price scheduled to take effect at a specific start timestamp.
     */
    SCHEDULED,

    /**
     * Previously active price that has been superseded by a newer price revision.
     * Retained permanently for historical audit and grandfathered subscriber reference.
     */
    SUPERSEDED,

    /**
     * A scheduled future price change that was cancelled prior to taking effect.
     */
    CANCELLED;

    public boolean isCurrentlyApplicable() {
        return this == ACTIVE;
    }
}
