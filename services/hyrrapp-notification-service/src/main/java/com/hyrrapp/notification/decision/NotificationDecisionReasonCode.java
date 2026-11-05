package com.hyrrapp.notification.decision;

/**
 * Module 31: Standardized, structured reason codes for notification relevance,
 * priority assignment, and channel selection decisions.
 * Supports debugging and future explainability (Module 32).
 */
public enum NotificationDecisionReasonCode {

    // Relevance Reasons
    RELEVANT_OPERATIONAL,
    RELEVANT_SECURITY_MANDATORY,
    RELEVANT_TRANSACTIONAL,
    IRRELEVANT_UNSUPPORTED_TYPE,
    IRRELEVANT_RECIPIENT_INACTIVE,
    IRRELEVANT_STALE_EVENT,
    IRRELEVANT_ALREADY_DELIVERED,

    // Security & Tenant Boundary Reasons
    CROSS_TENANT_VIOLATION,
    MANDATORY_SECURITY_OVERRIDE,
    UNAUTHENTICATED_CALLER,

    // Channel Selection & Preference Reasons
    CHANNEL_SELECTED,
    PREFERENCE_CHANNEL_DISABLED,
    PREFERENCE_CATEGORY_DISABLED,
    DEFERRED_QUIET_HOURS,
    DEFERRED_DIGEST,
    CHANNEL_NOT_OPERATIONAL,
    CHANNEL_NOT_SUPPORTED_FOR_FEATURE,
    CHANNEL_MISSING_PREREQUISITE,

    // Entitlement & Usage Control Reasons
    SUBSCRIPTION_ENTITLEMENT_DENIED,
    RATE_LIMIT_EXCEEDED,

    // Suppression & Fallback Reasons
    RECIPIENT_SUPPRESSED,
    POLICY_SUPPRESSED,
    FALLBACK_CHANNEL_ACTIVATED,
    FALLBACK_PROHIBITED,
    DEPENDENCY_UNAVAILABLE_FAIL_CLOSED
}

