package com.hyrrapp.common.event;

/**
 * Interface for deduplicating event messages to ensure effectively-once business processing.
 */
public interface EventIdempotencyGuard {

    /**
     * Checks if the event has already been successfully processed by the given consumer.
     */
    boolean isDuplicate(String eventId, String consumerName);

    /**
     * Records the event as successfully processed by the given consumer.
     */
    void markProcessed(String eventId, String consumerName);

    /**
     * Clears tracked idempotency keys (useful for test isolation).
     */
    void clear();
}
