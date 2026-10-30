package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.inbox.*;
import com.hyrrapp.config.CorrelationContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Enterprise Consumer Coordinator for Recruitment Inter-Service Messaging (Module 30).
 *
 * Guarantees:
 * 1. CloudEvents-compatible envelope invariant validation
 * 2. Multi-tenant boundary isolation and tracing context propagation
 * 3. Monotonic causal aggregate ordering validation
 * 4. 3-Tier Consumer Inbox deduplication (L1 cache / L2 DB lease locking)
 * 5. Atomic local transaction uniting domain mutations and inbox state transition
 * 6. Poison event isolation (quarantine without burn-out retries) vs transient retry backoff
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentConsumerCoordinator {

    private final ConsumerInboxService consumerInboxService;
    private final AggregateOrderingGuard aggregateOrderingGuard;
    private final ConsumerRetryPolicy retryPolicy;

    @Autowired(required = false)
    private ConsumerInboxMetrics metrics;

    /**
     * Dispatches an event envelope to the given recruitment consumer under full inbox idempotency protection.
     *
     * @return true if business logic was executed, false if skipped as duplicate or active concurrent claim.
     */
    public boolean dispatch(RecruitmentEventConsumer consumer, EventEnvelope<Map<String, Object>> envelope) {
        if (consumer == null) {
            throw new IllegalArgumentException("RecruitmentEventConsumer must not be null");
        }
        if (envelope == null) {
            throw new IllegalArgumentException("Event envelope must not be null");
        }
        if (envelope.getEventId() == null || envelope.getEventId().isBlank()) {
            throw new IllegalArgumentException("Event envelope eventId must not be null or blank");
        }
        if (envelope.getEventType() == null || envelope.getEventType().isBlank()) {
            throw new IllegalArgumentException("Event envelope eventType must not be null or blank");
        }

        String consumerName = consumer.getConsumerName();
        String eventId = envelope.getEventId();
        String tenantId = envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null;

        // Extract aggregate version if available from metadata or envelope
        Long aggregateVersion = null;
        if (envelope.getMetadata() != null && envelope.getMetadata().containsKey("aggregateVersion")) {
            try {
                aggregateVersion = Long.parseLong(envelope.getMetadata().get("aggregateVersion"));
            } catch (NumberFormatException ignored) {
            }
        }

        ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                .eventId(eventId)
                .consumerName(consumerName)
                .eventType(envelope.getEventType())
                .eventVersion(envelope.getEventVersion())
                .topic("hyrrapp.recruitment.events.v1")
                .partitionId(0)
                .kafkaOffset(0L)
                .messageKey(envelope.getAggregateId())
                .aggregateId(envelope.getAggregateId())
                .aggregateVersion(aggregateVersion)
                .tenantId(tenantId)
                .build();

        // 1. Establish MDC Tracing Context
        String traceId = envelope.getTraceId() != null ? envelope.getTraceId()
                : (envelope.getMetadata() != null ? envelope.getMetadata().get("traceId") : null);
        if (traceId != null && !traceId.isBlank()) {
            MDC.put(CorrelationContext.MDC_KEY_TRACE_ID, traceId);
        }
        if (envelope.getCorrelationId() != null && !envelope.getCorrelationId().isBlank()) {
            MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, envelope.getCorrelationId());
        }
        MDC.put("eventId", eventId);
        MDC.put("consumerName", consumerName);
        if (tenantId != null) {
            MDC.put("tenantId", tenantId);
        }

        try {
            // 2. Aggregate Ordering & Sequence Guard
            if (metadata.aggregateId() != null && metadata.aggregateVersion() != null) {
                AggregateOrderingResult orderingResult = aggregateOrderingGuard.evaluateOrdering(
                        consumerName, metadata.aggregateId(), metadata.aggregateVersion()
                );

                if (orderingResult.status() == AggregateOrderingResult.Status.DUPLICATE_STALE) {
                    log.info("Consumer Inbox suppressed stale event for aggregate [{}] v{}: eventId={}",
                            metadata.aggregateId(), metadata.aggregateVersion(), eventId);
                    if (metrics != null) {
                        metrics.recordOrderingViolation(consumerName, "duplicate_stale");
                    }
                    return false;
                }

                if (orderingResult.status() == AggregateOrderingResult.Status.SEQUENCE_GAP_DETECTED) {
                    log.error("Consumer Inbox detected sequence gap for aggregate [{}] v{}: eventId={}",
                            metadata.aggregateId(), metadata.aggregateVersion(), eventId);
                    if (metrics != null) {
                        metrics.recordOrderingViolation(consumerName, "sequence_gap");
                    }
                    throw new IllegalStateException("Sequence gap detected for aggregate " + metadata.aggregateId() + ": " + orderingResult.message());
                }
            }

            // 3. Fast In-Memory / Deduplication check
            if (consumerInboxService.isAlreadyProcessed(eventId, consumerName)) {
                log.info("Consumer [{}] already processed event [{}] - skipping duplicate delivery", consumerName, eventId);
                if (metrics != null) {
                    metrics.recordDuplicate(consumerName, "already_processed");
                }
                return false;
            }

            // 4. Atomic Execution with Lease Claim & Failure Routing
            Optional<Boolean> executionResult = consumerInboxService.executeTransactional(
                    metadata,
                    Duration.ofMinutes(5),
                    retryPolicy.getMaxRetries(),
                    () -> {
                        log.info("Consumer [{}] executing business handler for event [{}] ({})",
                                consumerName, eventId, envelope.getEventType());
                        consumer.processEvent(envelope);
                        return true;
                    }
            );

            return executionResult.orElse(false);

        } catch (Exception ex) {
            log.error("Consumer [{}] failed during event [{}] processing: {}",
                    consumerName, eventId, ex.getMessage());
            throw ex;
        } finally {
            MDC.remove(CorrelationContext.MDC_KEY_TRACE_ID);
            MDC.remove(CorrelationContext.MDC_KEY_CORRELATION_ID);
            MDC.remove("eventId");
            MDC.remove("consumerName");
            MDC.remove("tenantId");
        }
    }
}

