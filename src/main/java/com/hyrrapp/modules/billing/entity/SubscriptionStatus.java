package com.hyrrapp.modules.billing.entity;

public enum SubscriptionStatus {
    TRIALING,
    ACTIVE,
    PAST_DUE,
    IN_GRACE_PERIOD,
    CANCEL_SCHEDULED,
    CANCELED,
    EXPIRED,
    INCOMPLETE,
    SUSPENDED
}
