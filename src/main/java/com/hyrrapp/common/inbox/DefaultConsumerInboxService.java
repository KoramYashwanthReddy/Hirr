package com.hyrrapp.common.inbox;

import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Production implementation of the Consumer Inbox Pattern (Module 21).
 *
 * Guarantees effectively-once business processing through:
 * 1. Database-enforced uniqueness constraints on (event_id, consumer_name)
 * 2. Time-bounded processing lease claiming to handle concurrent workers safely
 * 3. Atomic local database transaction commit uniting business mutations and inbox success
 * 4. Stale claim recovery after consumer crash
 * 5. Monotonic per-aggregate sequence validation
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DefaultConsumerInboxService implements ConsumerInboxService {

    private final ConsumerInboxRepository consumerInboxRepository;
    private final AggregateOrderingGuard aggregateOrderingGuard;
    private final ConsumerInboxMetrics metrics;

    @Override
    @Transactional(readOnly = true)
    public boolean isAlreadyProcessed(String eventId, String consumerName) {
        if (eventId == null || consumerName == null) {
            return false;
        }
        return consumerInboxRepository.findByEventIdAndConsumerName(eventId, consumerName)
                .map(e -> isProcessedStatus(e.getStatus()))
                .orElse(false);
    }

    private boolean isProcessedStatus(String status) {
        return ConsumerInboxStatus.PROCESSED.name().equalsIgnoreCase(status)
                || ConsumerInboxStatus.COMPLETED.name().equalsIgnoreCase(status);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public IdempotencyClaimResult claimExecution(ConsumerRecordMetadata metadata, Duration leaseDuration) {
        if (metadata == null) {
            throw new IllegalArgumentException("ConsumerRecordMetadata must not be null");
        }
        Duration safeLease = (leaseDuration != null && !leaseDuration.isNegative() && !leaseDuration.isZero())
                ? leaseDuration
                : Duration.ofMinutes(5);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime leaseCutoff = now.plus(safeLease);

        Optional<ConsumerInboxEntity> existingOpt = consumerInboxRepository
                .findByEventIdAndConsumerName(metadata.eventId(), metadata.consumerName());

        if (existingOpt.isPresent()) {
            ConsumerInboxEntity existing = existingOpt.get();
            if (isProcessedStatus(existing.getStatus())) {
                log.info("Consumer Inbox duplicate suppressed: eventId={}, consumer={}",
                        metadata.eventId(), metadata.consumerName());
                metrics.recordDuplicate(metadata.consumerName(), "ALREADY_PROCESSED");
                return IdempotencyClaimResult.alreadyProcessed(existing);
            }

            // Check if active unexpired lease is held by another worker
            if (ConsumerInboxStatus.PROCESSING.name().equalsIgnoreCase(existing.getStatus())
                    && existing.getLeaseUntil() != null
                    && existing.getLeaseUntil().isAfter(now)) {
                log.warn("Concurrent duplicate rejected by active lease: eventId={}, consumer={}, leaseUntil={}",
                        metadata.eventId(), metadata.consumerName(), existing.getLeaseUntil());
                return IdempotencyClaimResult.concurrentActive(existing);
            }

            // Re-claim expired lease or RETRY_PENDING event
            existing.setStatus(ConsumerInboxStatus.PROCESSING.name());
            existing.setProcessingStartedAt(now);
            existing.setLeaseUntil(leaseCutoff);
            existing.setAttemptCount((existing.getAttemptCount() != null ? existing.getAttemptCount() : 1) + 1);
            ConsumerInboxEntity updated = consumerInboxRepository.save(existing);
            log.info("Consumer Inbox re-claimed event for retry/recovery: eventId={}, consumer={}, attempt={}",
                    metadata.eventId(), metadata.consumerName(), updated.getAttemptCount());
            return IdempotencyClaimResult.retryClaimed(updated);
        }

        // New event delivery: attempt to insert
        ConsumerInboxEntity newEntity = ConsumerInboxEntity.builder()
                .eventId(metadata.eventId())
                .consumerName(metadata.consumerName())
                .tenantId(metadata.tenantId())
                .eventType(metadata.eventType())
                .eventVersion(metadata.eventVersion())
                .topic(metadata.topic())
                .partitionId(metadata.partitionId())
                .kafkaOffset(metadata.kafkaOffset())
                .messageKey(metadata.messageKey())
                .aggregateId(metadata.aggregateId())
                .aggregateVersion(metadata.aggregateVersion())
                .status(ConsumerInboxStatus.PROCESSING.name())
                .processingStartedAt(now)
                .leaseUntil(leaseCutoff)
                .attemptCount(1)
                .metadata(metadata.metadata())
                .build();

        try {
            ConsumerInboxEntity saved = consumerInboxRepository.save(newEntity);
            log.info("Consumer Inbox claimed new delivery: eventId={}, consumer={}",
                    metadata.eventId(), metadata.consumerName());
            return IdempotencyClaimResult.newClaimed(saved);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Concurrent insert race resolved by unique constraint uk_consumer_inbox_event_consumer: eventId={}, consumer={}",
                    metadata.eventId(), metadata.consumerName());
            Optional<ConsumerInboxEntity> raced = consumerInboxRepository
                    .findByEventIdAndConsumerName(metadata.eventId(), metadata.consumerName());
            return raced.map(IdempotencyClaimResult::concurrentActive)
                    .orElseGet(() -> IdempotencyClaimResult.concurrentActive(newEntity));
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void markSuccess(String eventId, String consumerName) {
        if (eventId == null || consumerName == null) return;
        consumerInboxRepository.findByEventIdAndConsumerName(eventId, consumerName)
                .ifPresent(entity -> {
                    entity.setStatus(ConsumerInboxStatus.PROCESSED.name());
                    entity.setProcessedAt(LocalDateTime.now());
                    entity.setLeaseUntil(null);
                    entity.setLastError(null);
                    consumerInboxRepository.save(entity);
                    log.debug("Consumer Inbox marked PROCESSED: eventId={}, consumer={}", eventId, consumerName);
                });
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void markFailure(String eventId, String consumerName, Throwable error, int maxRetries) {
        if (eventId == null || consumerName == null) return;
        consumerInboxRepository.findByEventIdAndConsumerName(eventId, consumerName)
                .ifPresent(entity -> {
                    int attempts = entity.getAttemptCount() != null ? entity.getAttemptCount() : 1;
                    String errMsg = error != null ? (error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName()) : "Unknown error";
                    entity.setLastError(errMsg);
                    entity.setLeaseUntil(null);

                    boolean isTransient = isTransientError(error);

                    if (!isTransient) {
                        entity.setStatus(ConsumerInboxStatus.QUARANTINED.name());
                        log.error("Consumer Inbox marked QUARANTINED (poison event/permanent error): eventId={}, consumer={}, error={}",
                                eventId, consumerName, errMsg);
                        metrics.recordFailure(consumerName, "quarantined");
                    } else if (attempts >= maxRetries) {
                        entity.setStatus(ConsumerInboxStatus.DEAD_LETTER.name());
                        log.error("Consumer Inbox marked DEAD_LETTER after {} attempts: eventId={}, consumer={}, error={}",
                                attempts, eventId, consumerName, errMsg);
                        metrics.recordFailure(consumerName, "dead_letter");
                    } else {
                        entity.setStatus(ConsumerInboxStatus.RETRY_PENDING.name());
                        log.warn("Consumer Inbox marked RETRY_PENDING (attempt {}/{}): eventId={}, consumer={}, error={}",
                                attempts, maxRetries, eventId, consumerName, errMsg);
                        metrics.recordFailure(consumerName, "retry_pending");
                    }
                    consumerInboxRepository.save(entity);
                });
    }

    private boolean isTransientError(Throwable error) {
        if (error == null) return true;
        if (error instanceof IllegalArgumentException ||
                error instanceof jakarta.validation.ValidationException ||
                error instanceof com.fasterxml.jackson.core.JsonProcessingException ||
                error instanceof SecurityException) {
            return false;
        }
        return true;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverStaleProcessingClaims(Duration leaseDuration) {
        LocalDateTime now = LocalDateTime.now();
        List<ConsumerInboxEntity> stale = consumerInboxRepository
                .findByStatusAndLeaseUntilBefore(ConsumerInboxStatus.PROCESSING.name(), now);

        int count = 0;
        for (ConsumerInboxEntity record : stale) {
            record.setStatus(ConsumerInboxStatus.RETRY_PENDING.name());
            record.setLeaseUntil(null);
            consumerInboxRepository.save(record);
            count++;
            log.warn("Recovered stale processing lease: eventId={}, consumer={}, startedAt={}",
                    record.getEventId(), record.getConsumerName(), record.getProcessingStartedAt());
        }
        return count;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public <T> Optional<T> executeTransactional(ConsumerRecordMetadata metadata,
                                                Duration leaseDuration,
                                                int maxRetries,
                                                Supplier<T> businessAction) {
        if (metadata == null || businessAction == null) {
            throw new IllegalArgumentException("metadata and businessAction are required for transactional inbox execution");
        }
        metrics.recordReceived(metadata.consumerName(), metadata.eventType());

        // 1. Check Monotonic Aggregate Ordering if version is contractually provided
        if (metadata.aggregateId() != null && metadata.aggregateVersion() != null) {
            AggregateOrderingResult orderingResult = aggregateOrderingGuard.evaluateOrdering(
                    metadata.consumerName(), metadata.aggregateId(), metadata.aggregateVersion()
            );

            if (orderingResult.status() == AggregateOrderingResult.Status.DUPLICATE_STALE) {
                log.info("Suppressed stale event for aggregate [{}] v{}: eventId={}",
                        metadata.aggregateId(), metadata.aggregateVersion(), metadata.eventId());
                metrics.recordOrderingViolation(metadata.consumerName(), "duplicate_stale");
                return Optional.empty();
            }

            if (orderingResult.status() == AggregateOrderingResult.Status.SEQUENCE_GAP_DETECTED) {
                log.error("Sequence gap detected for aggregate [{}] v{}: eventId={}",
                        metadata.aggregateId(), metadata.aggregateVersion(), metadata.eventId());
                metrics.recordOrderingViolation(metadata.consumerName(), "sequence_gap");
                throw new IllegalStateException(orderingResult.message());
            }
        }

        // 2. Claim idempotent execution with time-bounded lease
        IdempotencyClaimResult claim = claimExecution(metadata, leaseDuration);
        if (!claim.canExecute()) {
            if (claim.status() == IdempotencyClaimResult.Status.ALREADY_PROCESSED) {
                metrics.recordDuplicate(metadata.consumerName(), "already_processed");
            } else {
                metrics.recordDuplicate(metadata.consumerName(), "concurrent_race");
            }
            return Optional.empty();
        }

        // 3. Execute business mutation and commit atomically with inbox success
        try {
            T result = businessAction.get();
            markSuccess(metadata.eventId(), metadata.consumerName());
            metrics.recordProcessed(metadata.consumerName(), metadata.eventType());
            return Optional.ofNullable(result);
        } catch (RuntimeException ex) {
            markFailure(metadata.eventId(), metadata.consumerName(), ex, maxRetries);
            throw ex;
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int purgeCompletedInboxRecords(int retentionDays) {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("retentionDays must be at least 1");
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        int deleted = consumerInboxRepository.deleteByStatusAndProcessedAtBefore(cutoff);
        log.info("Purged {} completed consumer inbox records older than {} days (cutoff: {})",
                deleted, retentionDays, cutoff);
        return deleted;
    }
}
