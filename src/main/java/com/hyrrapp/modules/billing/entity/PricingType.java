package com.hyrrapp.modules.billing.entity;

/**
 * Commercial pricing classification for subscription offerings.
 */
public enum PricingType {
    /**
     * Standard recurring catalog price.
     */
    STANDARD,

    /**
     * Temporary promotional or discounted price with fixed duration.
     */
    PROMOTIONAL,

    /**
     * Grandfathered legacy price preserved for existing active subscribers.
     */
    GRANDFATHERED,

    /**
     * Volume or usage tiered pricing.
     */
    TIERED
}
