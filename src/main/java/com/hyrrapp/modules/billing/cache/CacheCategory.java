package com.hyrrapp.modules.billing.cache;

/**
 * Functional cache categories for billing, plan catalog, and subscription operations.
 */
public enum CacheCategory {
    PLAN_CATALOG("hirr:billing:plans:v1", 300, true, "Public subscription plan catalog"),
    PLAN_PRICING("hirr:billing:price:v1", 300, true, "Plan version prices and currency amounts"),
    SUBSCRIPTION_SUMMARY("hirr:billing:sub:v1", 120, true, "Active subscription details and tier boundaries"),
    ENTITLEMENTS("hirr:billing:entitlement:v1", 60, true, "Centralized entitlement evaluations and feature capability overrides"),
    USAGE_SUMMARY("hirr:billing:usage:v1", 60, false, "Aggregated usage summaries and quota evaluations"),
    ORGANIZATION_BILLING("hirr:billing:org:v1", 180, true, "Organization billing profile and company seat allocations"),
    SUPER_ADMIN_SETTINGS("hirr:billing:settings:v1", 300, true, "Super Admin billing and platform configuration");

    private final String keyPrefix;
    private final long defaultTtlSeconds;
    private final boolean staleWriteProtected;
    private final String description;

    CacheCategory(String keyPrefix, long defaultTtlSeconds, boolean staleWriteProtected, String description) {
        this.keyPrefix = keyPrefix;
        this.defaultTtlSeconds = defaultTtlSeconds;
        this.staleWriteProtected = staleWriteProtected;
        this.description = description;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public long getDefaultTtlSeconds() {
        return defaultTtlSeconds;
    }

    public boolean isStaleWriteProtected() {
        return staleWriteProtected;
    }

    public String getDescription() {
        return description;
    }
}
