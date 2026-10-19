package com.hyrrapp.modules.billing.checkout;

/**
 * Types of commercial purchase operations supported by the checkout orchestration engine.
 */
public enum CheckoutOperationType {
    /** Initial subscription purchase for an individual or company billing account */
    NEW_SUBSCRIPTION,

    /** Subscription renewal cycle purchase */
    RENEWAL,

    /** Plan change (Upgrade or Downgrade) with proration calculation */
    PLAN_CHANGE,

    /** Conversion of an active or expired trial to a paid subscription */
    TRIAL_CONVERSION
}
