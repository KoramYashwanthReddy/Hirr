package com.hyrrapp.common.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory thread-safe bounded Quarantine (Dead-Letter) buffer (Module 15).
 */
@Slf4j
@Component
public class DefaultEventQuarantineRegistry implements EventQuarantineRegistry {

    private final HyrrAppEventProperties properties;
    private final ObjectMapper objectMapper;
    private final ConcurrentLinkedDeque<QuarantinedEventRecord> quarantineBuffer = new ConcurrentLinkedDeque<>();
    private final AtomicLong totalQuarantinedCount = new AtomicLong(0);

    public DefaultEventQuarantineRegistry(HyrrAppEventProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = (objectMapper != null) ? objectMapper.copy() : new ObjectMapper();
    }

    @Override
    public void recordQuarantine(EventEnvelope<?> envelope, String consumerName, String failureReason, Throwable cause, int attempts) {
        totalQuarantinedCount.incrementAndGet();

        String payloadJson = "{}";
        if (envelope != null && envelope.getPayload() != null) {
            try {
                payloadJson = objectMapper.writeValueAsString(envelope.getPayload());
            } catch (Exception ex) {
                payloadJson = "{\"serializationError\": \"" + ex.getMessage() + "\"}";
            }
        }

        String errorDetails = cause != null ? cause.getClass().getName() + ": " + cause.getMessage() : "No exception details";

        QuarantinedEventRecord record = QuarantinedEventRecord.builder()
                .eventId(envelope != null ? envelope.getEventId() : "unknown")
                .eventType(envelope != null ? envelope.getEventType() : "unknown")
                .eventVersion(envelope != null ? envelope.getEventVersion() : 1)
                .producer(envelope != null ? envelope.getProducer() : "unknown")
                .tenantId(envelope != null ? envelope.getTenantId() : null)
                .correlationId(envelope != null ? envelope.getCorrelationId() : null)
                .consumerName(consumerName != null ? consumerName : "unknown")
                .failureReason(failureReason != null ? failureReason : "Unspecified failure")
                .errorDetails(errorDetails)
                .payloadJson(payloadJson)
                .attemptCount(attempts)
                .build();

        quarantineBuffer.addFirst(record);

        int maxCapacity = properties != null ? properties.getQuarantineCapacity() : 500;
        while (quarantineBuffer.size() > maxCapacity) {
            quarantineBuffer.pollLast();
        }

        log.error("EVENT QUARANTINED (Dead-Lettered): ID={}, Type={}, Consumer={}, Attempts={}, Reason={}",
                record.getEventId(), record.getEventType(), record.getConsumerName(), attempts, failureReason);
    }

    @Override
    public List<QuarantinedEventRecord> getQuarantinedEvents() {
        return Collections.unmodifiableList(new ArrayList<>(quarantineBuffer));
    }

    @Override
    public long getQuarantineCount() {
        return totalQuarantinedCount.get();
    }

    @Override
    public Optional<QuarantinedEventRecord> findById(String eventId) {
        if (eventId == null) return Optional.empty();
        return quarantineBuffer.stream()
                .filter(r -> eventId.equals(r.getEventId()))
                .findFirst();
    }

    @Override
    public void clear() {
        quarantineBuffer.clear();
        totalQuarantinedCount.set(0);
    }
}
