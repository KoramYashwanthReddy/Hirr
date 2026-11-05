package com.hyrrapp.modules.billing.webhook;

/**
 * Processing status for durable billing webhook events.
 */
public enum WebhookProcessingStatus {
    /**
     * Webhook request received, authenticated, and durably persisted; queued for processing.
     */
    ACCEPTED,

    /**
     * Currently claimed by an event processor worker.
     */
    PROCESSING,

    /**
     * Successfully processed and financial / subscription side effects applied.
     */
    PROCESSED,

    /**
     * Non-retryable processing failure (e.g., amount mismatch, malformed payload, account mismatch).
     */
    FAILED,

    /**
     * Transient failure encountered; scheduled for retry with exponential backoff.
     */
    RETRY_SCHEDULED,

    /**
     * Maximum retry attempts exhausted without success; moved to dead-letter state for manual investigation.
     */
    DEAD_LETTERED,

    /**
     * Valid authenticated event whose event type is not relevant to subscription billing.
     */
    IGNORED_UNSUPPORTED,

    /**
     * Duplicate provider event delivery; recorded without re-executing financial side effects.
     */
    DUPLICATE,

    /**
     * Event requires manual or administrative reconciliation review (e.g. chargeback/dispute opened).
     */
    RECONCILIATION_REQUIRED
}
