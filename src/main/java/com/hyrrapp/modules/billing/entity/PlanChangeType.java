package com.hyrrapp.modules.billing.entity;

/**
 * Categorization of subscription plan changes.
 */
public enum PlanChangeType {
    UPGRADE,
    DOWNGRADE,
    SAME_TIER_CROSSGRADE,
    INTERVAL_CHANGE
}
