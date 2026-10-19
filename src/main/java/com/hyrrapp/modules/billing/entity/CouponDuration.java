package com.hyrrapp.modules.billing.entity;

/**
 * Duration for which a coupon discount applies to a subscription.
 */
public enum CouponDuration {
    /**
     * Applies to the initial invoice / first billing cycle only.
     */
    ONCE,

    /**
     * Applies to a specific number of recurring billing periods.
     */
    RECURRING,

    /**
     * Applies perpetually to every recurring billing period for the life of the subscription.
     */
    FOREVER
}
