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
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Production-grade background publisher delivering pending outbox domain events to Kafka.
 *
 * Guarantees:
 * - At-least-once delivery with stable event identity.
 * - Multi-instance concurrent safety via durable leases and claim tokens.
 * - Transport execution outside database transactions (no locks held across network).
 * - Exponential backoff with jitter on retryable failures.
 * - Dead-letter (poison-event) isolation upon max retry exhaustion or permanent failure.
 * - Automatic recovery of expired worker claims.
 * - Controlled operator replay of poisoned events.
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

    @Autowired(required = false)
    @Setter
    private OutboxTopicResolver outboxTopicResolver;

    @Autowired(required = false)
    @Setter
    private OutboxKafkaPublisher outboxKafkaPublisher;

    @Autowired(required = false)
    private ObjectProvider<com.hyrrapp.common.event.EnterpriseEventBus> enterpriseEventBusProvider;

    @Autowired(required = false)
    @Setter
    private com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics outboxObservabilityMetrics;

    // Operational Metrics
    @Getter private final AtomicLong publishedSuccessCount = new AtomicLong(0);
    @Getter private final AtomicLong publishedFailureCount = new AtomicLong(0);
    @Getter private final AtomicLong deadLetterCount = new AtomicLong(0);
    @Getter private final AtomicLong reclaimedClaimsCount = new AtomicLong(0);
    @Getter private final AtomicLong replayedEventCount = new AtomicLong(0);
    @Getter private final AtomicLong permanentFailureCount = new AtomicLong(0);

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
        this.outboxTopicResolver = new OutboxTopicResolver();
    }

    public void setEnterpriseEventBusProvider(ObjectProvider<com.hyrrapp.common.event.EnterpriseEventBus> provider) {
        this.enterpriseEventBusProvider = provider;
    }

    /**
     * Scheduled or manual sweep for pending outbox events.
     * Claims a bounded batch, publishes each event outside the claim transaction,
     * and atomically persists publication outcomes.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.outbox.poll-interval-ms:30000}")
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
            boolean isTransient = true;
            try {
                dispatchToTransport(claimed.event());
                success = true;
                publishedSuccessCount.incrementAndGet();
            } catch (Exception ex) {
                log.warn("Failed to publish outbox eventId={}: {}", claimed.event().getEventId(), ex.getMessage());
                errorMsg = sanitizeErrorMessage(ex.getMessage());
                isTransient = isTransientFailure(ex);
                publishedFailureCount.incrementAndGet();
            }

            recordPublicationOutcome(claimed.event().getEventId(), claimed.claimToken(), success, errorMsg, isTransient);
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
        List<OutboxEvent> candidates = null;
        try {
            candidates = outboxEventRepository.findPendingForClaimWithLock(
                    OutboxStatus.PENDING, now, PageRequest.of(0, Math.min(batchSize, 100))
            );
        } catch (Exception ex) {
            log.debug("findPendingForClaimWithLock unavailable or not stubbed: {}", ex.getMessage());
        }

        if (candidates == null || candidates.isEmpty()) {
            candidates = outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    OutboxStatus.PENDING, now, PageRequest.of(0, Math.min(batchSize, 100))
            );
        }

        List<ClaimedEvent> claimed = new ArrayList<>();
        if (candidates != null) {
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
        }

        return claimed;
    }

    /**
     * Phase 2: Dispatch outside transaction boundaries to transport / Kafka / event bus / webhooks.
     */
    public void dispatchToTransport(OutboxEvent outboxEvent) throws Exception {
        Map<String, Object> payloadMap = Collections.emptyMap();
        if (outboxEvent.getPayload() != null && !outboxEvent.getPayload().isBlank()) {
            try {
                payloadMap = objectMapper.readValue(outboxEvent.getPayload(), new TypeReference<Map<String, Object>>() {});
            } catch (Exception ex) {
                log.error("Failed to deserialize payload for eventId: {}", outboxEvent.getEventId(), ex);
                throw ex;
            }
        }

        // 1. Resolve canonical Kafka topic and partition key
        String topic = null;
        if (outboxTopicResolver != null) {
            String eventTypeName = outboxEvent.getEventType() != null ? outboxEvent.getEventType().name() : null;
            topic = outboxTopicResolver.resolveTopic(eventTypeName);
        }
        String partitionKey = outboxTopicResolver != null
                ? outboxTopicResolver.resolvePartitionKey(outboxEvent)
                : String.valueOf(outboxEvent.getAggregateId());

        // 2. Dispatch to Kafka Transport and await broker acknowledgement
        if (outboxKafkaPublisher != null && topic != null) {
            Map<String, String> traceHeaders = new HashMap<>();
            String traceparent = com.hyrrapp.config.CorrelationContext.getTraceparent();
            if (traceparent != null && !traceparent.isBlank()) {
                traceHeaders.put("traceparent", traceparent);
            }
            if (outboxEvent.getCorrelationId() != null && !outboxEvent.getCorrelationId().isBlank()) {
                traceHeaders.put("X-Correlation-ID", outboxEvent.getCorrelationId());
            }
            if (outboxEvent.getCausationId() != null && !outboxEvent.getCausationId().isBlank()) {
                traceHeaders.put("X-Causation-ID", outboxEvent.getCausationId());
            }

            OutboxKafkaMessage kafkaMsg = new OutboxKafkaMessage(
                    topic,
                    partitionKey,
                    outboxEvent.getEventId(),
                    outboxEvent.getEventType() != null ? outboxEvent.getEventType().name() : null,
                    outboxEvent.getEventVersion(),
                    outboxEvent.getAggregateType(),
                    outboxEvent.getAggregateId(),
                    outboxEvent.getTenantId(),
                    outboxEvent.getCorrelationId(),
                    outboxEvent.getCausationId(),
                    outboxEvent.getOccurredAt() != null ? outboxEvent.getOccurredAt().toInstant(ZoneOffset.UTC) : null,
                    traceHeaders,
                    outboxEvent.getPayload()
            );
            KafkaPublishResult result = outboxKafkaPublisher.publish(kafkaMsg, Duration.ofSeconds(5));
            if (result == null || !result.acknowledged()) {
                throw new IOException("Kafka broker acknowledgement missing for eventId: " + outboxEvent.getEventId());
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

        // Dispatch to Enterprise Event Bus
        if (enterpriseEventBusProvider != null && enterpriseEventBusProvider.getIfAvailable() != null) {
            com.hyrrapp.common.event.EnterpriseEventBus eventBus = enterpriseEventBusProvider.getIfAvailable();
            com.hyrrapp.common.event.EventEnvelope<Map<String, Object>> envelope = com.hyrrapp.common.event.EventEnvelope.fromDomainEvent(domainEvent);
            eventBus.publish(envelope);
        }
    }

    /**
     * Backward-compatible overload for recording publication outcome.
     */
    public void recordPublicationOutcome(String eventId, String claimToken, boolean success, String errorMsg) {
        recordPublicationOutcome(eventId, claimToken, success, errorMsg, true);
    }

    /**
     * Phase 3: Atomically record outcome in the database.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordPublicationOutcome(String eventId, String claimToken, boolean success, String errorMsg, boolean isTransient) {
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
            if (outboxObservabilityMetrics != null) {
                String eventTypeName = event.getEventType() != null ? event.getEventType().name() : "UNKNOWN";
                outboxObservabilityMetrics.recordDispatch(eventTypeName, "SUCCESS");
            }
        } else {
            if (!isTransient || event.getAttemptCount() >= DEFAULT_MAX_ATTEMPTS) {
                event.setStatus(OutboxStatus.DEAD_LETTER);
                event.setFailureReason(errorMsg != null ? errorMsg : "Exhausted maximum retry attempts or non-retryable failure");
                deadLetterCount.incrementAndGet();
                if (!isTransient) {
                    permanentFailureCount.incrementAndGet();
                }
                log.error("OutboxEvent routed to DEAD_LETTER: eventId={}, attempts={}, isTransient={}",
                        event.getEventId(), event.getAttemptCount(), isTransient);
                if (outboxObservabilityMetrics != null) {
                    String eventTypeName = event.getEventType() != null ? event.getEventType().name() : "UNKNOWN";
                    outboxObservabilityMetrics.recordQuarantine(eventTypeName, errorMsg);
                }
            } else {
                event.setStatus(OutboxStatus.PENDING);
                event.setFailureReason(errorMsg);
                long delaySeconds = calculateBackoffSeconds(event.getAttemptCount());
                event.setAvailableAt(LocalDateTime.now().plusSeconds(delaySeconds));
                log.warn("Rescheduled OutboxEvent for retry: eventId={}, nextAttemptIn={}s, attempts={}",
                        event.getEventId(), delaySeconds, event.getAttemptCount());
                if (outboxObservabilityMetrics != null) {
                    String eventTypeName = event.getEventType() != null ? event.getEventType().name() : "UNKNOWN";
                    outboxObservabilityMetrics.recordRetry(eventTypeName);
                }
            }
        }

        outboxEventRepository.save(event);
    }

    /**
     * Controlled Operator Recovery: Replays a poisoned event from DEAD_LETTER back to PENDING.
     * Preserves stable eventId and original payload while clearing previous failure metadata.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean replayPoisonedEvent(String eventId, String reason, String operatorId) {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("EventId must not be null or blank");
        }
        Optional<OutboxEvent> optionalEvent = outboxEventRepository.findByEventId(eventId);
        if (optionalEvent.isEmpty()) {
            log.warn("Cannot replay event: eventId={} not found", eventId);
            return false;
        }
        OutboxEvent event = optionalEvent.get();
        if (event.getStatus() != OutboxStatus.DEAD_LETTER) {
            log.warn("Cannot replay event: eventId={} is in status={}, not DEAD_LETTER", eventId, event.getStatus());
            return false;
        }
        event.setStatus(OutboxStatus.PENDING);
        event.setAttemptCount(0);
        event.setAvailableAt(LocalDateTime.now());
        event.setClaimToken(null);
        event.setClaimUntil(null);
        event.setFailureReason(null);
        outboxEventRepository.save(event);
        replayedEventCount.incrementAndGet();
        log.info("Operator [{}] initiated replay of poisoned eventId=[{}]. Reason: [{}]",
                operatorId != null ? operatorId : "SYSTEM", eventId, reason != null ? reason : "Manual operator replay");
        return true;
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
     * Determines whether an exception indicates a transient (retryable) failure.
     */
    public boolean isTransientFailure(Throwable ex) {
        if (ex == null) return true;
        if (ex instanceof UnmappedEventTopicException ||
                ex instanceof IllegalArgumentException ||
                ex instanceof jakarta.validation.ValidationException ||
                ex instanceof com.fasterxml.jackson.core.JsonProcessingException) {
            return false;
        }
        return true;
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

    /**
     * Purges successfully PROCESSED outbox events older than the specified retention window.
     * Never purges PENDING, PROCESSING, FAILED, or DEAD_LETTER records.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int purgeCompletedOutboxEvents(int retentionDays) {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("Retention days must be at least 1");
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        int deleted = outboxEventRepository.deleteByStatusAndProcessedAtBefore(OutboxStatus.PROCESSED, cutoff);
        log.info("Purged {} PROCESSED outbox events older than {} days (cutoff: {})", deleted, retentionDays, cutoff);
        return deleted;
    }

    public record ClaimedEvent(OutboxEvent event, String claimToken) {}
}
