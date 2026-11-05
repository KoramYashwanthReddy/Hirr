package com.hyrrapp.notification.service;

import com.hyrrapp.notification.entity.NotificationConsumerInbox;
import com.hyrrapp.notification.repository.NotificationConsumerInboxRepository;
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
 * Module 13: Service-Owned Consumer Inbox & Aggregate Ordering Coordinator
 * for hyrrapp-notification-service.
 *
 * Enforces:
 * 1. Atomic consumer deduplication backed by notification_consumer_inbox (event_id, consumer_name).
 * 2. Lease-based concurrent worker protection and crash recovery.
 * 3. Per-aggregate monotonic sequence checking (suppressing stale/out-of-order versions).
 * 4. Retryable vs. poison-pill quarantine classification.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationConsumerInboxCoordinator {

    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_PROCESSED = "PROCESSED";
    public static final String STATUS_RETRY_PENDING = "RETRY_PENDING";
    public static final String STATUS_DEAD_LETTER = "DEAD_LETTER";
    public static final String STATUS_QUARANTINED = "QUARANTINED";

    private static final int DEFAULT_MAX_RETRIES = 3;
    private static final Duration DEFAULT_LEASE = Duration.ofMinutes(5);

    private final NotificationConsumerInboxRepository inboxRepository;

    @Transactional(propagation = Propagation.REQUIRED)
    public <T> Optional<T> executeIdempotently(
            String eventId,
            String consumerName,
            String eventType,
            Integer eventVersion,
            String tenantId,
            String aggregateId,
            Long aggregateVersion,
            Supplier<T> businessAction
    ) {
        if (eventId == null || eventId.isBlank() || consumerName == null || consumerName.isBlank()) {
            throw new IllegalArgumentException("eventId and consumerName are required for durable inbox execution");
        }

        // 1. Per-aggregate monotonic ordering check when aggregateId + aggregateVersion are provided
        if (aggregateId != null && !aggregateId.isBlank() && aggregateVersion != null) {
            Optional<NotificationConsumerInbox> latestProcessed = inboxRepository
                    .findTopByConsumerNameAndAggregateIdAndStatusOrderByAggregateVersionDesc(
                            consumerName, aggregateId, STATUS_PROCESSED);
            if (latestProcessed.isPresent() && latestProcessed.get().getAggregateVersion() != null) {
                long highestVersion = latestProcessed.get().getAggregateVersion();
                if (aggregateVersion <= highestVersion) {
                    log.info("Suppressing stale/out-of-order eventId={} for aggregate={} (incoming v{} <= processed v{})",
                            eventId, aggregateId, aggregateVersion, highestVersion);
                    return Optional.empty();
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();
        Optional<NotificationConsumerInbox> existingOpt = inboxRepository.findByEventIdAndConsumerName(eventId, consumerName);

        NotificationConsumerInbox inboxRecord;
        if (existingOpt.isPresent()) {
            NotificationConsumerInbox existing = existingOpt.get();
            if (STATUS_PROCESSED.equalsIgnoreCase(existing.getStatus())) {
                log.info("Duplicate event suppressed by NotificationConsumerInbox: eventId={}, consumer={}", eventId, consumerName);
                return Optional.empty();
            }
            if (STATUS_PROCESSING.equalsIgnoreCase(existing.getStatus())
                    && existing.getLeaseUntil() != null
                    && existing.getLeaseUntil().isAfter(now)) {
                log.warn("Concurrent worker lease active for eventId={}, consumer={}", eventId, consumerName);
                return Optional.empty();
            }
            existing.setStatus(STATUS_PROCESSING);
            existing.setProcessingStartedAt(now);
            existing.setLeaseUntil(now.plus(DEFAULT_LEASE));
            existing.setAttemptCount((existing.getAttemptCount() != null ? existing.getAttemptCount() : 1) + 1);
            inboxRecord = inboxRepository.saveAndFlush(existing);
        } else {
            NotificationConsumerInbox created = NotificationConsumerInbox.builder()
                    .eventId(eventId)
                    .consumerName(consumerName)
                    .eventType(eventType)
                    .eventVersion(eventVersion != null ? eventVersion : 1)
                    .tenantId(tenantId)
                    .aggregateId(aggregateId)
                    .aggregateVersion(aggregateVersion)
                    .status(STATUS_PROCESSING)
                    .attemptCount(1)
                    .processingStartedAt(now)
                    .leaseUntil(now.plus(DEFAULT_LEASE))
                    .build();
            try {
                inboxRecord = inboxRepository.saveAndFlush(created);
            } catch (DataIntegrityViolationException ex) {
                log.warn("Concurrent insert race caught by uk_notif_inbox_event_consumer for eventId={}, consumer={}",
                        eventId, consumerName);
                return Optional.empty();
            }
        }

        // 2. Execute business mutation atomically within the same transaction
        try {
            T result = businessAction.get();
            inboxRecord.setStatus(STATUS_PROCESSED);
            inboxRecord.setProcessedAt(LocalDateTime.now());
            inboxRecord.setLeaseUntil(null);
            inboxRecord.setLastError(null);
            inboxRepository.save(inboxRecord);
            return Optional.ofNullable(result);
        } catch (RuntimeException ex) {
            recordFailureState(inboxRecord, ex);
            throw ex;
        }
    }

    private void recordFailureState(NotificationConsumerInbox inboxRecord, RuntimeException ex) {
        inboxRecord.setLeaseUntil(null);
        inboxRecord.setLastError(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
        boolean nonRetryable = ex instanceof IllegalArgumentException || ex instanceof SecurityException;
        if (nonRetryable) {
            inboxRecord.setStatus(STATUS_QUARANTINED);
        } else if (inboxRecord.getAttemptCount() != null && inboxRecord.getAttemptCount() >= DEFAULT_MAX_RETRIES) {
            inboxRecord.setStatus(STATUS_DEAD_LETTER);
        } else {
            inboxRecord.setStatus(STATUS_RETRY_PENDING);
        }
        inboxRepository.save(inboxRecord);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverExpiredLeases() {
        LocalDateTime now = LocalDateTime.now();
        List<NotificationConsumerInbox> expired = inboxRepository.findByStatusAndLeaseUntilBefore(STATUS_PROCESSING, now);
        for (NotificationConsumerInbox record : expired) {
            record.setLeaseUntil(null);
            if (record.getAttemptCount() != null && record.getAttemptCount() >= DEFAULT_MAX_RETRIES) {
                record.setStatus(STATUS_DEAD_LETTER);
                record.setLastError("Consumer lease expired and max retries exhausted");
            } else {
                record.setStatus(STATUS_RETRY_PENDING);
            }
            inboxRepository.save(record);
        }
        return expired.size();
    }
}

