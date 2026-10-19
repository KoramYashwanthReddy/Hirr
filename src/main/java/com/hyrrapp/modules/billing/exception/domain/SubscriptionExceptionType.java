package com.hyrrapp.modules.billing.exception.domain;

import lombok.Getter;

@Getter
public enum SubscriptionExceptionType {

    // Lifecycle
    ACCESS_EXTENSION(SubscriptionExceptionCategory.LIFECYCLE, "Temporary access extension for account or subscription"),
    GRACE_PERIOD_EXTENSION(SubscriptionExceptionCategory.LIFECYCLE, "Approved extension of dunning grace period date"),
    SUSPENSION_EXEMPTION(SubscriptionExceptionCategory.LIFECYCLE, "Controlled exemption from automated suspension"),
    EXPIRY_DATE_ADJUSTMENT(SubscriptionExceptionCategory.LIFECYCLE, "Approved adjustment of expiry or billing anchor date"),

    // Entitlement
    FEATURE_GRANT(SubscriptionExceptionCategory.ENTITLEMENT, "Temporary grant of a specific feature capability"),
    CAPABILITY_OVERRIDE(SubscriptionExceptionCategory.ENTITLEMENT, "Temporary override of capability parameters"),
    PLAN_CAPABILITY_EXCEPTION(SubscriptionExceptionCategory.ENTITLEMENT, "Controlled plan-level capability exception"),

    // Capacity & Quota
    QUOTA_INCREASE(SubscriptionExceptionCategory.CAPACITY, "Temporary increase in resource quota quantity"),
    USAGE_LIMIT_ADJUSTMENT(SubscriptionExceptionCategory.CAPACITY, "Approved adjustment of metered usage limits"),
    SEAT_LIMIT_EXCEPTION(SubscriptionExceptionCategory.CAPACITY, "Temporary extra seat capacity for organization"),
    CAPACITY_ADJUSTMENT(SubscriptionExceptionCategory.CAPACITY, "Contract or operational capacity adjustment"),

    // Billing
    BILLING_SCHEDULE_ADJUSTMENT(SubscriptionExceptionCategory.BILLING, "Approved billing schedule or invoice cycle adjustment"),
    COMMERCIAL_ADJUSTMENT(SubscriptionExceptionCategory.BILLING, "Contract-authorized commercial or discount adjustment"),
    BILLING_CORRECTION(SubscriptionExceptionCategory.BILLING, "Controlled administrative billing correction");

    private final SubscriptionExceptionCategory category;
    private final String description;

    SubscriptionExceptionType(SubscriptionExceptionCategory category, String description) {
        this.category = category;
        this.description = description;
    }
}
