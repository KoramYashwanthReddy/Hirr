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
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryEnqueuer;

@Service
@Slf4j
public class DomainEventPublisherImpl implements DomainEventPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final ObjectMapper objectMapper;
    private final WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;

    public DomainEventPublisherImpl(OutboxEventRepository outboxEventRepository, ApplicationEventPublisher applicationEventPublisher, ObjectMapper objectMapper) {
        this(outboxEventRepository, applicationEventPublisher, objectMapper, event -> { });
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DomainEventPublisherImpl(OutboxEventRepository outboxEventRepository, ApplicationEventPublisher applicationEventPublisher, ObjectMapper objectMapper, WebhookDeliveryEnqueuer webhookDeliveryEnqueuer) {
        this.outboxEventRepository = outboxEventRepository;
        this.applicationEventPublisher = applicationEventPublisher;
        this.objectMapper = objectMapper;
        this.webhookDeliveryEnqueuer = webhookDeliveryEnqueuer;
    }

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

        String eventId = (event.getEventId() != null && !event.getEventId().isBlank())
                ? event.getEventId()
                : java.util.UUID.randomUUID().toString();

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .eventId(eventId)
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
                .occurredAt(event.getOccurredAt())
                .availableAt(event.getAvailableAt())
                .build();

        outboxEventRepository.save(outboxEvent);
        // Delivery registration is part of the same transaction as the outbox row.
        // A persistence failure must roll back the event publication; it must not
        // be reported as a successfully registered delivery.
        webhookDeliveryEnqueuer.enqueue(event);

        log.info("Persisted OutboxEvent ID: {}, EventType: {}, Aggregate: {}#{}",
                outboxEvent.getEventId(), outboxEvent.getEventType(),
                outboxEvent.getAggregateType(), outboxEvent.getAggregateId());

        applicationEventPublisher.publishEvent(event);
    }
}
