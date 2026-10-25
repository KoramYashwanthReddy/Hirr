package com.hyrrapp.common.event;

import java.util.concurrent.CompletableFuture;

/**
 * Enterprise Event Publisher interface (Module 15).
 * Encapsulates broker-neutral event publishing with validation, automatic correlation &
 * tenant context stamping, transaction synchronization, and asynchronous dispatch options.
 */
public interface EventPublisher {

    /**
     * Publishes an event envelope synchronously or through in-process bus routing.
     */
    void publish(EventEnvelope<?> envelope);

    /**
     * Publishes an event envelope asynchronously via the configured worker thread pool.
     */
    CompletableFuture<Void> publishAsync(EventEnvelope<?> envelope);

    /**
     * Publishes an event envelope synchronized with PostgreSQL transaction commit.
     * Guarantees that uncommitted or rolled-back transactions never publish external events.
     */
    void publishPostCommit(EventEnvelope<?> envelope);
}
