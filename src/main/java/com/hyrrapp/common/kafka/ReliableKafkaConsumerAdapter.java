package com.hyrrapp.common.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.inbox.ConsumerInboxMetrics;
import com.hyrrapp.common.inbox.ConsumerInboxService;
import com.hyrrapp.common.inbox.ConsumerRecordMetadata;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Consumer;

/**
 * Enterprise Consumer Coordinator Adapter for Message Listeners (Module 21).
 *
 * Implements strict, reliable acknowledgment semantics:
 * 1. Offsets are acknowledged ONLY AFTER the database-local business transaction and inbox record commit.
 * 2. Duplicate deliveries skip business mutations and safely acknowledge the offset.
 * 3. Poison events and retry-exhausted failures are routed to the paired .dlq topic before acknowledging.
 * 4. If a DLQ publication fails, the message is NEVER acknowledged and remains recoverable in Kafka.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReliableKafkaConsumerAdapter {

    private final ConsumerInboxService consumerInboxService;
    private final DeadLetterPublisher deadLetterPublisher;
    private final ConsumerInboxMetrics metrics;
    private final ObjectMapper objectMapper;

    /**
     * Processes an incoming Kafka record safely and executes manual offset acknowledgment.
     */
    public <T> boolean processRecord(EventEnvelope<T> envelope,
                                     String consumerName,
                                     String topic,
                                     int partition,
                                     long offset,
                                     String messageKey,
                                     ConsumerAcknowledgment acknowledgment,
                                     Consumer<EventEnvelope<T>> businessHandler) {
        if (envelope == null || envelope.getEventId() == null || envelope.getEventId().isBlank()) {
            log.error("Rejecting invalid Kafka record without EventEnvelope or eventId: topic={}, partition={}, offset={}",
                    topic, partition, offset);
            // Poison message without envelope: route to DLQ if possible
            ConsumerRecordMetadata poisonMeta = ConsumerRecordMetadata.builder()
                    .eventId("malformed-offset-" + partition + "-" + offset)
                    .consumerName(consumerName)
                    .topic(topic)
                    .partitionId(partition)
                    .kafkaOffset(offset)
                    .messageKey(messageKey)
                    .build();

            boolean dlqSuccess = deadLetterPublisher.publishToDeadLetterTopic(
                    poisonMeta, "malformed-record", new IllegalArgumentException("Missing EventEnvelope or eventId")
            );
            if (dlqSuccess && acknowledgment != null) {
                acknowledgment.acknowledge();
            }
            return false;
        }

        Long aggVersion = null;
        if (envelope.getMetadata() != null && envelope.getMetadata().containsKey("aggregateVersion")) {
            try {
                aggVersion = Long.parseLong(envelope.getMetadata().get("aggregateVersion"));
            } catch (Exception ignored) {
            }
        }

        ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                .eventId(envelope.getEventId())
                .consumerName(consumerName)
                .eventType(envelope.getEventType())
                .eventVersion(envelope.getEventVersion())
                .topic(topic)
                .partitionId(partition)
                .kafkaOffset(offset)
                .messageKey(messageKey)
                .aggregateId(envelope.getAggregateId())
                .aggregateVersion(aggVersion)
                .tenantId(envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null)
                .build();

        // 1. Establish Distributed Tracing & MDC Correlation for Async Consumer (Module 23)
        String traceId = (envelope.getTraceId() != null && !envelope.getTraceId().isBlank())
                ? envelope.getTraceId()
                : (envelope.getMetadata() != null ? envelope.getMetadata().get("traceId") : null);
        String correlationId = envelope.getCorrelationId();

        if (traceId != null && !traceId.isBlank()) {
            org.slf4j.MDC.put(com.hyrrapp.config.CorrelationContext.MDC_KEY_TRACE_ID, traceId);
        }
        if (correlationId != null && !correlationId.isBlank()) {
            org.slf4j.MDC.put(com.hyrrapp.config.CorrelationContext.MDC_KEY_CORRELATION_ID, correlationId);
        }
        org.slf4j.MDC.put("eventId", envelope.getEventId());
        org.slf4j.MDC.put("consumerName", consumerName);

        try {
            consumerInboxService.executeTransactional(
                    metadata,
                    Duration.ofMinutes(5),
                    3,
                    () -> {
                        businessHandler.accept(envelope);
                        return true;
                    }
            );

            // Database transaction committed successfully -> acknowledge Kafka offset
            if (acknowledgment != null) {
                acknowledgment.acknowledge();
                log.debug("Acknowledged Kafka offset: topic={}, partition={}, offset={}, eventId={}",
                        topic, partition, offset, envelope.getEventId());
            }
            return true;
        } catch (Exception ex) {
            log.error("Consumer processing failed for eventId [{}], consumer [{}]: {}",
                    envelope.getEventId(), consumerName, ex.getMessage());

            // Attempt durable handoff to Dead Letter Topic
            String payloadJson = "{}";
            try {
                payloadJson = objectMapper.writeValueAsString(envelope);
            } catch (Exception ignored) {
            }

            boolean dlqSuccess = deadLetterPublisher.publishToDeadLetterTopic(metadata, payloadJson, ex);
            if (dlqSuccess) {
                metrics.recordDlqHandoff(consumerName, topic);
                if (acknowledgment != null) {
                    acknowledgment.acknowledge();
                    log.info("Handed off to DLQ and acknowledged offset: topic={}, partition={}, offset={}, eventId={}",
                            topic, partition, offset, envelope.getEventId());
                }
                return false;
            } else {
                log.error("CRITICAL: DLQ publication failed for event [{}]. Refusing to acknowledge offset to prevent silent message loss!",
                        envelope.getEventId());
                // Do NOT acknowledge; let Kafka container retry or pause
                throw new IllegalStateException("DLQ handoff failed for event: " + envelope.getEventId(), ex);
            }
        } finally {
            org.slf4j.MDC.remove(com.hyrrapp.config.CorrelationContext.MDC_KEY_TRACE_ID);
            org.slf4j.MDC.remove(com.hyrrapp.config.CorrelationContext.MDC_KEY_CORRELATION_ID);
            org.slf4j.MDC.remove("eventId");
            org.slf4j.MDC.remove("consumerName");
        }
    }
}
