package com.hyrrapp.notification.entity;

/**
 * Module 24: Standardized failure classifications aligning with Module 10 distributed reliability.
 */
public enum FailureClassification {
    /**
     * Transient network disconnect or socket error (retryable).
     */
    TRANSIENT_NETWORK,

    /**
     * Downstream service timed out (retryable).
     */
    DOWNSTREAM_TIMEOUT,

    /**
     * Rate limited by downstream provider (HTTP 429) (retryable with backoff).
     */
    RATE_LIMITED,

    /**
     * Schema or payload validation failed (non-retryable permanent failure).
     */
    PERMANENT_VALIDATION,

    /**
     * Explicitly rejected by tenant or system notification policy (terminal).
     */
    POLICY_REJECTED,

    /**
     * Recipient is suppressed or revoked consent (terminal skipped).
     */
    SUPPRESSED_OR_UNCONSENTED,

    /**
     * Referenced business event (e.g. interview) was cancelled or deleted (terminal skipped).
     */
    CANCELLED_BUSINESS_EVENT,

    /**
     * Unclassified or unexpected system error.
     */
    UNKNOWN
}

