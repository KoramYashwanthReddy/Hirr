package com.hyrrapp.common.inbox;

import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;

/**
 * Result of attempting to claim an inbox record for processing (Module 21).
 */
public record IdempotencyClaimResult(
        Status status,
        ConsumerInboxEntity existingEntity,
        String reason
) {
    public enum Status {
        /** New delivery claimed successfully; worker must proceed with business mutation */
        NEW_CLAIMED,

        /** Already successfully processed; consumer must skip execution and ack offset */
        ALREADY_PROCESSED,

        /** Another worker holds an unexpired lease; consumer must not execute concurrently */
        CONCURRENT_PROCESSING_ACTIVE,

        /** Transient failure re-claimed after retry backoff; worker may proceed */
        RETRY_CLAIMED
    }

    public boolean canExecute() {
        return status == Status.NEW_CLAIMED || status == Status.RETRY_CLAIMED;
    }

    public static IdempotencyClaimResult newClaimed(ConsumerInboxEntity entity) {
        return new IdempotencyClaimResult(Status.NEW_CLAIMED, entity, "New event delivery claimed");
    }

    public static IdempotencyClaimResult alreadyProcessed(ConsumerInboxEntity entity) {
        return new IdempotencyClaimResult(Status.ALREADY_PROCESSED, entity, "Event already successfully PROCESSED");
    }

    public static IdempotencyClaimResult concurrentActive(ConsumerInboxEntity entity) {
        return new IdempotencyClaimResult(Status.CONCURRENT_PROCESSING_ACTIVE, entity, "Concurrent worker holds active processing lease");
    }

    public static IdempotencyClaimResult retryClaimed(ConsumerInboxEntity entity) {
        return new IdempotencyClaimResult(Status.RETRY_CLAIMED, entity, "Event re-claimed from RETRY_PENDING status");
    }
}
