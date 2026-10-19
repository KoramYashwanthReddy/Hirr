package com.hyrrapp.modules.automation.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Transactional Outbox Service guaranteeing atomic recording of domain events
 * within the active business database transaction.
 *
 * If the business transaction commits, the outbox event commits.
 * If the business transaction rolls back, the outbox event rolls back.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionalOutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    /**
     * Records a DomainEvent into the outbox table within the caller's active database transaction.
     * Uses Propagation.REQUIRED so it participates in the active transaction, or starts one if needed.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordEvent(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            throw new IllegalArgumentException("Cannot record null domain event or null eventType");
        }

        String payloadJson = "{}";
        try {
            payloadJson = objectMapper.writeValueAsString(event.getPayload());
        } catch (Exception ex) {
            log.error("Failed to serialize domain event payload for eventId: {}", event.getEventId(), ex);
        }

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .eventId(event.getEventId() != null ? event.getEventId() : UUID.randomUUID().toString())
                .eventType(event.getEventType())
                .aggregateType(event.getAggregateType() != null ? event.getAggregateType() : "UNKNOWN")
                .aggregateId(event.getAggregateId() != null ? event.getAggregateId() : 0L)
                .userId(event.getUserId())
                .tenantId(event.getTenantId())
                .correlationId(event.getCorrelationId())
                .causationId(event.getCausationId())
                .eventVersion(event.getEventVersion() != null ? event.getEventVersion() : 1)
                .aggregateVersion(event.getAggregateVersion())
                .payload(payloadJson)
                .status(OutboxStatus.PENDING)
                .attemptCount(0)
                .occurredAt(event.getOccurredAt() != null ? event.getOccurredAt() : LocalDateTime.now())
                .availableAt(event.getAvailableAt() != null ? event.getAvailableAt() : LocalDateTime.now())
                .build();

        OutboxEvent saved = outboxEventRepository.save(outboxEvent);
        log.info("Recorded OutboxEvent: eventId={}, eventType={}, aggregate={}#{}, tenantId={}",
                saved.getEventId(), saved.getEventType(), saved.getAggregateType(), saved.getAggregateId(), saved.getTenantId());
        return saved;
    }

    /**
     * Convenient helper to record domain events with standard parameters.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent recordEvent(EventType eventType,
                                   String aggregateType,
                                   Long aggregateId,
                                   Long userId,
                                   String tenantId,
                                   String correlationId,
                                   Map<String, Object> payload) {
        DomainEvent event = DomainEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .userId(userId)
                .tenantId(tenantId)
                .correlationId(correlationId)
                .payload(payload != null ? payload : Map.of())
                .occurredAt(LocalDateTime.now())
                .availableAt(LocalDateTime.now())
                .eventVersion(1)
                .build();

        return recordEvent(event);
    }
}
