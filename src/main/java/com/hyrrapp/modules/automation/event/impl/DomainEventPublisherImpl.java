package com.hyrrapp.modules.automation.event.impl;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DomainEventPublisherImpl implements DomainEventPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public void publish(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            log.warn("Attempted to publish null or untyped DomainEvent");
            return;
        }

        String payloadJson = "{}";
        try {
            payloadJson = objectMapper.writeValueAsString(event.getPayload());
        } catch (Exception ex) {
            log.error("Failed to serialize event payload for eventId: {}", event.getEventId(), ex);
        }

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .eventId(event.getEventId())
                .eventType(event.getEventType())
                .aggregateType(event.getAggregateType() != null ? event.getAggregateType() : "UNKNOWN")
                .aggregateId(event.getAggregateId() != null ? event.getAggregateId() : 0L)
                .userId(event.getUserId())
                .payload(payloadJson)
                .status(OutboxStatus.PENDING)
                .attemptCount(0)
                .occurredAt(event.getOccurredAt())
                .availableAt(event.getAvailableAt())
                .build();

        outboxEventRepository.save(outboxEvent);

        log.info("Persisted OutboxEvent ID: {}, EventType: {}, Aggregate: {}#{}",
                outboxEvent.getEventId(), outboxEvent.getEventType(),
                outboxEvent.getAggregateType(), outboxEvent.getAggregateId());

        applicationEventPublisher.publishEvent(event);
    }
}
