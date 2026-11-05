package com.hyrrapp.notification.enforcement;

/**
 * Module 28: Canonical machine-readable reason codes for notification entitlement
 * and usage control decisions.
 */
public enum EntitlementReasonCode {

    /**
     * Operation is entitled, within quota, and permitted to proceed.
     */
    ALLOWED,

    /**
     * Essential security and compliance notifications override commercial restrictions.
     */
    MANDATORY_SECURITY_BYPASS,

    /**
     * The requested feature is not included in the company's subscription plan.
     */
    FEATURE_NOT_ENTITLED,

    /**
     * The company's subscription is expired, suspended, or cancelled.
     */
    SUBSCRIPTION_INACTIVE,

    /**
     * The allocated usage quota for the current period has been fully consumed.
     */
    USAGE_LIMIT_REACHED,

    /**
     * Request frequency has exceeded the configured rate limit threshold.
     */
    RATE_LIMIT_EXCEEDED,

    /**
     * The caller lacks a valid authoritative tenant context or attempted cross-tenant access.
     */
    TENANT_CONTEXT_INVALID,

    /**
     * The authoritative subscription service could not provide entitlement state.
     */
    ENTITLEMENT_STATE_UNAVAILABLE,

    /**
     * A critical enforcement dependency (e.g. database/redis) is unavailable.
     */
    ENFORCEMENT_DEPENDENCY_UNAVAILABLE
}

