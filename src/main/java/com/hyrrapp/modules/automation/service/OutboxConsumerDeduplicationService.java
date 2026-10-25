package com.hyrrapp.modules.automation.service;

import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Consumer Idempotency & Deduplication Engine (Consumer Inbox Pattern).
 *
 * Guarantees that at-least-once outbox event deliveries do not cause duplicate
 * financial or business side-effects in downstream consumers.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxConsumerDeduplicationService {

    private final ConsumerInboxRepository consumerInboxRepository;

    /**
     * Checks if an event has already been successfully processed by the given consumer.
     */
    @Transactional(readOnly = true)
    public boolean isAlreadyProcessed(String eventId, String consumerName) {
        if (eventId == null || consumerName == null) {
            return false;
        }
        return consumerInboxRepository.existsByEventIdAndConsumerName(eventId, consumerName);
    }

    /**
     * Executes the given business action idempotently.
     * If the event was already processed by this consumer, execution is skipped and returns false.
     * If this is the first delivery, the business action is run and atomically recorded in the consumer inbox.
     *
     * @return true if executed, false if skipped as duplicate
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public boolean executeIfNew(String eventId, String consumerName, String tenantId, Runnable action) {
        if (eventId == null || consumerName == null) {
            throw new IllegalArgumentException("eventId and consumerName are required for idempotent consumer execution");
        }

        if (consumerInboxRepository.existsByEventIdAndConsumerName(eventId, consumerName)) {
            log.info("Duplicate event suppressed by Consumer Inbox: eventId={}, consumerName={}", eventId, consumerName);
            return false;
        }

        try {
            // Execute business logic
            action.run();

            // Record consumer receipt atomically
            ConsumerInboxEntity inboxRecord = ConsumerInboxEntity.builder()
                    .eventId(eventId)
                    .consumerName(consumerName)
                    .tenantId(tenantId)
                    .processedAt(LocalDateTime.now())
                    .status("PROCESSED")
                    .build();

            consumerInboxRepository.save(inboxRecord);
            log.info("Consumer Inbox recorded new delivery: eventId={}, consumerName={}", eventId, consumerName);
            return true;
        } catch (DataIntegrityViolationException ex) {
            log.warn("Concurrent duplicate delivery caught by Consumer Inbox unique constraint: eventId={}, consumer={}",
                    eventId, consumerName);
            return false;
        }
    }

    /**
     * Manually marks an event as processed for the consumer.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void markProcessed(String eventId, String consumerName, String tenantId, String metadata) {
        if (consumerInboxRepository.existsByEventIdAndConsumerName(eventId, consumerName)) {
            return;
        }
        ConsumerInboxEntity inboxRecord = ConsumerInboxEntity.builder()
                .eventId(eventId)
                .consumerName(consumerName)
                .tenantId(tenantId)
                .metadata(metadata)
                .processedAt(LocalDateTime.now())
                .status("PROCESSED")
                .build();
        consumerInboxRepository.save(inboxRecord);
    }

    /**
     * Executes the given value-returning supplier idempotently.
     * If the event was already processed, returns Optional.empty().
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public <T> java.util.Optional<T> executeSupplierIfNew(String eventId, String consumerName, String tenantId, java.util.function.Supplier<T> action) {
        if (eventId == null || consumerName == null) {
            throw new IllegalArgumentException("eventId and consumerName are required for idempotent consumer execution");
        }

        if (consumerInboxRepository.existsByEventIdAndConsumerName(eventId, consumerName)) {
            log.info("Duplicate event suppressed by Consumer Inbox: eventId={}, consumerName={}", eventId, consumerName);
            return java.util.Optional.empty();
        }

        try {
            T result = action.get();

            ConsumerInboxEntity inboxRecord = ConsumerInboxEntity.builder()
                    .eventId(eventId)
                    .consumerName(consumerName)
                    .tenantId(tenantId)
                    .processedAt(LocalDateTime.now())
                    .status("PROCESSED")
                    .build();

            consumerInboxRepository.save(inboxRecord);
            log.info("Consumer Inbox recorded new delivery: eventId={}, consumerName={}", eventId, consumerName);
            return java.util.Optional.ofNullable(result);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Concurrent duplicate delivery caught by Consumer Inbox unique constraint: eventId={}, consumer={}",
                    eventId, consumerName);
            return java.util.Optional.empty();
        }
    }

    /**
     * Purges successfully PROCESSED consumer inbox records older than the specified retention window.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int purgeCompletedInboxRecords(int retentionDays) {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("Retention days must be at least 1");
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        int deleted = consumerInboxRepository.deleteByStatusAndProcessedAtBefore(cutoff);
        log.info("Purged {} PROCESSED consumer inbox records older than {} days (cutoff: {})", deleted, retentionDays, cutoff);
        return deleted;
    }
}
