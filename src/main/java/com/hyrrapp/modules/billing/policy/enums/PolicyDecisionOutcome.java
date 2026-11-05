package com.hyrrapp.modules.billing.policy.enums;

/**
 * Standardized decision outcomes for policy evaluations (Module 30).
 */
public enum PolicyDecisionOutcome {
    /**
     * Policy evaluation permitted the requested feature, notification, or recommendation.
     */
    PERMITTED,

    /**
     * Denied because the company subscription is inactive, expired, canceled, or past-due.
     */
    DENIED_SUBSCRIPTION_INACTIVE,

    /**
     * Denied because the active subscription plan does not include the requested canonical recruitment feature.
     */
    DENIED_FEATURE_NOT_ENTITLED,

    /**
     * Denied because a company policy override has explicitly disabled or restricted the optional feature.
     */
    DENIED_COMPANY_OVERRIDE,

    /**
     * Denied because the recipient user has opted out, withdrawn consent, or disabled this notification category.
     */
    DENIED_USER_CONSENT,

    /**
     * Denied due to delivery suppression rules, bounce protection, quiet hours, or frequency caps.
     */
    DENIED_SUPPRESSION,

    /**
     * Denied fail-closed because an authoritative dependency (e.g. entitlement service, database) was unavailable.
     */
    DENIED_DEPENDENCY_FAILURE
}

