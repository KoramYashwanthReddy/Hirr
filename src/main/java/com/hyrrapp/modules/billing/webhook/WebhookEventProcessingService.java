package com.hyrrapp.modules.billing.webhook;

/**
 * Service orchestrating the reliable processing, payment verification reconciliation,
 * retry backoff, and dead-letter handling of accepted webhook events.
 */
public interface WebhookEventProcessingService {

    /**
     * Processes a single durably persisted webhook event.
     * Enforces payment reconciliation, amount/currency invariant validation,
     * stale event prevention, and subscription activation guards.
     *
     * @param eventId internal event record id (e.g. wh_evt_...)
     * @return updated BillingWebhookEventEntity
     */
    BillingWebhookEventEntity processEvent(String eventId);

    /** Executes event side effects in an isolated transaction. */
    BillingWebhookEventEntity processEventInTransaction(String eventId);

    /** Persists a failure after the side-effect transaction has rolled back. */
    BillingWebhookEventEntity recordProcessingFailure(String eventId, String category, String safeReason, boolean retryable);

    /** Starts processing in a committed, isolated transaction after webhook acceptance. */
    BillingWebhookEventEntity processEventAfterCommit(String eventId);

    /**
     * Re-processes a failed or dead-lettered event manually triggered by Super Admin.
     *
     * @param eventId internal event record id
     * @param actor administrative user email
     * @return updated BillingWebhookEventEntity
     */
    BillingWebhookEventEntity retryEventManually(String eventId, String actor);

    /**
     * Polls and processes eligible scheduled retry events and stale processing leases.
     *
     * @return number of events processed
     */
    int processEligibleRetries();
}
