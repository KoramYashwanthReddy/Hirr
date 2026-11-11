package com.hyrrapp.modules.referral.event.model;

/**
 * Categorization of event consumption failures to guide retry strategy and operational triage.
 */
public enum EventFailureClassification {
    /**
     * Temporary infrastructure or lock contention issues that can be retried with exponential backoff.
     */
    TRANSIENT,

    /**
     * Malformed payload, unsupported schema, missing mandatory identifiers, or programmatic bugs.
     */
    PERMANENT,

    /**
     * Stale events, terminal state conflicts, or duplicate invariants safely acknowledged.
     */
    BUSINESS_CONFLICT,

    /**
     * Unknown or deprecated event schema versions.
     */
    SCHEMA_UNSUPPORTED
}

