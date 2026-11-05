package com.hyrrapp.billing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.billing.dto.SubscriptionLifecycleEventPayload;
import com.hyrrapp.billing.entity.BillingOutboxEvent;
import com.hyrrapp.billing.repository.BillingOutboxEventRepository;
import com.hyrrapp.common.event.EventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingEventPublisher {

    private final BillingOutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void publishSubscriptionEvent(String eventType, SubscriptionLifecycleEventPayload payload, String correlationId) {
        try {
            String eventId = UUID.randomUUID().toString();
            EventEnvelope<SubscriptionLifecycleEventPayload> envelope = EventEnvelope.<SubscriptionLifecycleEventPayload>builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .eventVersion(1)
                    .occurredAt(Instant.now())
                    .producer("hyrrapp-billing-service")
                    .correlationId(correlationId != null ? correlationId : UUID.randomUUID().toString())
                    .tenantId(payload.getCompanyId())
                    .aggregateType("CompanySubscription")
                    .aggregateId(String.valueOf(payload.getSubscriptionId()))
                    .payload(payload)
                    .build();

            String jsonPayload = objectMapper.writeValueAsString(envelope);

            BillingOutboxEvent outboxEvent = BillingOutboxEvent.builder()
                    .eventId(eventId)
                    .eventType(eventType)
                    .aggregateId(String.valueOf(payload.getSubscriptionId()))
                    .tenantId(payload.getCompanyId())
                    .payload(jsonPayload)
                    .status(BillingOutboxEvent.Status.PENDING)
                    .createdAt(LocalDateTime.now())
                    .build();

            outboxEventRepository.save(outboxEvent);
            log.info("[Outbox] Queued subscription event '{}' (id={}) for subscription {} tenant {}",
                    eventType, eventId, payload.getSubscriptionId(), payload.getCompanyId());

        } catch (Exception e) {
            log.error("Failed to enqueue subscription lifecycle event into outbox: {}", e.getMessage(), e);
            throw new RuntimeException("Error persisting outbox event: " + e.getMessage(), e);
        }
    }
}

