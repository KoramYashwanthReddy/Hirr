package com.hyrrapp.modules.billing.idempotency;

/**
 * Status lifecycle of a distributed idempotent operation.
 */
public enum IdempotencyRecordStatus {
    /**
     * Initial registration created; awaiting processing.
     */
    PENDING,

    /**
     * Logical operation request received and registered durably.
     */
    RECEIVED,

    /**
     * Operation is currently being executed by a designated worker holding a valid lease.
     */
    IN_PROGRESS,

    /**
     * External provider or gateway call was dispatched; awaiting authoritative callback or settlement inquiry.
     */
    WAITING_FOR_EXTERNAL_RESULT,

    /**
     * Transient failure encountered; backoff retry scheduled under bounded policy.
     */
    RETRY_SCHEDULED,

    /**
     * Operation completed successfully; financial side-effect produced and cached.
     */
    SUCCEEDED,

    /**
     * Operation encountered a transient failure and is eligible for safe retry with the same key.
     */
    FAILED_RETRYABLE,

    /**
     * Operation failed permanently (e.g. validation failure, declined card) and should not be retried with the same key.
     */
    FAILED_FINAL,

    /**
     * Downstream gateway or network timed out; outcome at provider is ambiguous.
     * Requires status inquiry / reconciliation before safe retry.
     */
    OUTCOME_UNKNOWN,

    /**
     * Ambiguous outcome flagged for administrative or automated reconciliation.
     */
    RECONCILIATION_REQUIRED,

    /**
     * Operation explicitly cancelled prior to execution or by admin reconciliation.
     */
    CANCELLED
}
