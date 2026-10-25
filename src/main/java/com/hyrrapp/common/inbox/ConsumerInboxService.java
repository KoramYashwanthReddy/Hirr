package com.hyrrapp.common.inbox;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Enterprise Consumer Inbox Service Contract (Module 21).
 *
 * Provides transactional deduplication, concurrency protection, state machine management,
 * and crash recovery for all event consumers across HirrApp.
 */
public interface ConsumerInboxService {

    /**
     * Checks if an event has already been successfully processed by the given consumer.
     */
    boolean isAlreadyProcessed(String eventId, String consumerName);

    /**
     * Attempts to claim an event for processing within a time-bounded lease.
     */
    IdempotencyClaimResult claimExecution(ConsumerRecordMetadata metadata, Duration leaseDuration);

    /**
     * Marks an active inbox record as successfully PROCESSED.
     */
    void markSuccess(String eventId, String consumerName);

    /**
     * Marks an active inbox record as failed, advancing to RETRY_PENDING or DEAD_LETTER.
     */
    void markFailure(String eventId, String consumerName, Throwable error, int maxRetries);

    /**
     * Recovers abandoned processing claims from crashed worker instances whose leases have expired.
     */
    int recoverStaleProcessingClaims(Duration leaseDuration);

    /**
     * Executes business logic and records inbox receipt in an atomic database transaction.
     */
    <T> Optional<T> executeTransactional(ConsumerRecordMetadata metadata,
                                         Duration leaseDuration,
                                         int maxRetries,
                                         Supplier<T> businessAction);

    /**
     * Purges successfully PROCESSED inbox records older than retentionDays.
     */
    int purgeCompletedInboxRecords(int retentionDays);
}
