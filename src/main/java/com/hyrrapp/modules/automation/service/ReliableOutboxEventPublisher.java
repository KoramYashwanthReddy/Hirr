package com.hyrrapp.modules.automation.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryEnqueuer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Production-grade background publisher delivering pending outbox domain events.
 *
 * Guarantees:
 * - At-least-once delivery with stable event identity.
 * - Multi-instance concurrent safety via durable leases and claim tokens.
 * - Transport execution outside database transactions (no locks held across network).
 * - Exponential backoff with jitter on retryable failures.
 * - Dead-letter queue routing upon max retry exhaustion.
 * - Automatic recovery of expired worker claims.
 */
@Service
@Slf4j
public class ReliableOutboxEventPublisher {

    private static final int DEFAULT_BATCH_SIZE = 25;
    private static final int DEFAULT_LEASE_SECONDS = 30;
    private static final int DEFAULT_MAX_ATTEMPTS = 5;
    private static final int DEFAULT_INITIAL_BACKOFF_SECONDS = 2;
    private static final int DEFAULT_MAX_BACKOFF_SECONDS = 300;

    private final OutboxEventRepository outboxEventRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;
    private final ObjectMapper objectMapper;

    // Operational Metrics
    @Getter private final AtomicLong publishedSuccessCount = new AtomicLong(0);
    @Getter private final AtomicLong publishedFailureCount = new AtomicLong(0);
    @Getter private final AtomicLong deadLetterCount = new AtomicLong(0);
    @Getter private final AtomicLong reclaimedClaimsCount = new AtomicLong(0);

    public ReliableOutboxEventPublisher(OutboxEventRepository outboxEventRepository,
                                        ApplicationEventPublisher applicationEventPublisher,
                                        ObjectMapper objectMapper) {
        this(outboxEventRepository, applicationEventPublisher, event -> {}, objectMapper);
    }

    @Autowired
    public ReliableOutboxEventPublisher(OutboxEventRepository outboxEventRepository,
                                        ApplicationEventPublisher applicationEventPublisher,
                                        WebhookDeliveryEnqueuer webhookDeliveryEnqueuer,
                                        ObjectMapper objectMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.applicationEventPublisher = applicationEventPublisher;
        this.webhookDeliveryEnqueuer = webhookDeliveryEnqueuer;
        this.objectMapper = objectMapper;
    }

    /**
     * Scheduled or manual sweep for pending outbox events.
     * Claims a bounded batch, publishes each event outside the claim transaction,
     * and atomically persists publication outcomes.
     */
    @Scheduled(fixedDelay = 5000)
    public int publishPendingEvents() {
        return publishPendingEvents(DEFAULT_BATCH_SIZE);
    }

    public int publishPendingEvents(int batchSize) {
        List<ClaimedEvent> claimedEvents = claimPendingBatch(batchSize);
        if (claimedEvents.isEmpty()) {
            return 0;
        }

        int processed = 0;
        for (ClaimedEvent claimed : claimedEvents) {
            boolean success = false;
            String errorMsg = null;
            try {
                dispatchToTransport(claimed.event());
                success = true;
                publishedSuccessCount.incrementAndGet();
            } catch (Exception ex) {
                log.warn("Failed to publish outbox eventId={}: {}", claimed.event().getEventId(), ex.getMessage());
                errorMsg = sanitizeErrorMessage(ex.getMessage());
                publishedFailureCount.incrementAndGet();
            }

            recordPublicationOutcome(claimed.event().getEventId(), claimed.claimToken(), success, errorMsg);
            processed++;
        }

        return processed;
    }

    /**
     * Phase 1: Atomically claim a batch of pending events using lease tokens.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<ClaimedEvent> claimPendingBatch(int batchSize) {
        LocalDateTime now = LocalDateTime.now();
        List<OutboxEvent> candidates = outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                OutboxStatus.PENDING, now, PageRequest.of(0, Math.min(batchSize, 100))
        );

        List<ClaimedEvent> claimed = new ArrayList<>();
        for (OutboxEvent event : candidates) {
            String token = UUID.randomUUID().toString();
            event.setStatus(OutboxStatus.PROCESSING);
            event.setClaimToken(token);
            event.setClaimUntil(now.plusSeconds(DEFAULT_LEASE_SECONDS));
            event.setLastAttemptAt(now);
            event.setAttemptCount(event.getAttemptCount() + 1);

            outboxEventRepository.save(event);
            claimed.add(new ClaimedEvent(event, token));
        }

        return claimed;
    }

    /**
     * Phase 2: Dispatch outside transaction boundaries to transport / internal event bus / webhooks.
     */
    private void dispatchToTransport(OutboxEvent outboxEvent) {
        Map<String, Object> payloadMap = Collections.emptyMap();
        if (outboxEvent.getPayload() != null && !outboxEvent.getPayload().isBlank()) {
            try {
                payloadMap = objectMapper.readValue(outboxEvent.getPayload(), new TypeReference<Map<String, Object>>() {});
            } catch (Exception ex) {
                log.error("Failed to deserialize payload for eventId: {}", outboxEvent.getEventId(), ex);
            }
        }

        DomainEvent domainEvent = DomainEvent.builder()
                .eventId(outboxEvent.getEventId())
                .eventType(outboxEvent.getEventType())
                .aggregateType(outboxEvent.getAggregateType())
                .aggregateId(outboxEvent.getAggregateId())
                .userId(outboxEvent.getUserId())
                .tenantId(outboxEvent.getTenantId())
                .correlationId(outboxEvent.getCorrelationId())
                .causationId(outboxEvent.getCausationId())
                .eventVersion(outboxEvent.getEventVersion() != null ? outboxEvent.getEventVersion() : 1)
                .aggregateVersion(outboxEvent.getAggregateVersion())
                .occurredAt(outboxEvent.getOccurredAt())
                .availableAt(outboxEvent.getAvailableAt())
                .payload(payloadMap)
                .build();

        // Dispatch to internal Spring Application listeners
        applicationEventPublisher.publishEvent(domainEvent);

        // Dispatch to existing Webhook Delivery Engine idempotently
        if (webhookDeliveryEnqueuer != null) {
            webhookDeliveryEnqueuer.enqueue(domainEvent);
        }
    }

    /**
     * Phase 3: Atomically record outcome in the database.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordPublicationOutcome(String eventId, String claimToken, boolean success, String errorMsg) {
        Optional<OutboxEvent> optionalEvent = outboxEventRepository.findByEventIdAndClaimToken(eventId, claimToken);
        if (optionalEvent.isEmpty()) {
            log.warn("Cannot record outcome: claim for eventId={} has expired or was stolen by another worker", eventId);
            return;
        }

        OutboxEvent event = optionalEvent.get();
        event.setClaimToken(null);
        event.setClaimUntil(null);

        if (success) {
            event.setStatus(OutboxStatus.PROCESSED);
            event.setProcessedAt(LocalDateTime.now());
            event.setFailureReason(null);
            log.info("Successfully published OutboxEvent: eventId={}, eventType={}", event.getEventId(), event.getEventType());
        } else {
            if (event.getAttemptCount() >= DEFAULT_MAX_ATTEMPTS) {
                event.setStatus(OutboxStatus.DEAD_LETTER);
                event.setFailureReason(errorMsg != null ? errorMsg : "Exhausted maximum retry attempts");
                deadLetterCount.incrementAndGet();
                log.error("OutboxEvent routed to DEAD_LETTER: eventId={}, attempts={}", event.getEventId(), event.getAttemptCount());
            } else {
                event.setStatus(OutboxStatus.PENDING);
                event.setFailureReason(errorMsg);
                long delaySeconds = calculateBackoffSeconds(event.getAttemptCount());
                event.setAvailableAt(LocalDateTime.now().plusSeconds(delaySeconds));
                log.warn("Rescheduled OutboxEvent for retry: eventId={}, nextAttemptIn={}s, attempts={}",
                        event.getEventId(), delaySeconds, event.getAttemptCount());
            }
        }

        outboxEventRepository.save(event);
    }

    /**
     * Reclaims stuck events whose leases have expired (e.g. worker crashed during dispatch).
     */
    @Scheduled(fixedDelay = 60000)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverExpiredClaims() {
        LocalDateTime now = LocalDateTime.now();
        List<OutboxEvent> expired = outboxEventRepository.findByStatusAndClaimUntilBefore(OutboxStatus.PROCESSING, now);
        int recovered = 0;
        for (OutboxEvent event : expired) {
            event.setClaimToken(null);
            event.setClaimUntil(null);
            if (event.getAttemptCount() >= DEFAULT_MAX_ATTEMPTS) {
                event.setStatus(OutboxStatus.DEAD_LETTER);
                event.setFailureReason("Lease expired and maximum retry attempts exhausted");
                deadLetterCount.incrementAndGet();
            } else {
                event.setStatus(OutboxStatus.PENDING);
                event.setAvailableAt(now);
            }
            outboxEventRepository.save(event);
            recovered++;
            reclaimedClaimsCount.incrementAndGet();
        }

        if (recovered > 0) {
            log.info("Recovered {} expired outbox claims", recovered);
        }
        return recovered;
    }

    /**
     * Computes exponential backoff with randomized jitter.
     */
    public long calculateBackoffSeconds(int attemptCount) {
        long exponential = (long) Math.min(
                DEFAULT_INITIAL_BACKOFF_SECONDS * Math.pow(2, Math.max(0, attemptCount - 1)),
                DEFAULT_MAX_BACKOFF_SECONDS
        );
        long jitter = (long) (Math.random() * 3); // 0-2 seconds jitter
        return exponential + jitter;
    }

    private String sanitizeErrorMessage(String msg) {
        if (msg == null) return "Publication failure";
        String trimmed = msg.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    public record ClaimedEvent(OutboxEvent event, String claimToken) {}
}
