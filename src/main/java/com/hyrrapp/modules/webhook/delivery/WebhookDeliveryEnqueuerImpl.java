package com.hyrrapp.modules.webhook.delivery;

import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor @Slf4j
public class WebhookDeliveryEnqueuerImpl implements WebhookDeliveryEnqueuer {
    private static final Set<EventType> SUPPORTED = Set.of(EventType.USER_REGISTERED, EventType.PASSWORD_RESET_REQUESTED, EventType.APPLICATION_CREATED, EventType.APPLICATION_SUBMITTED, EventType.APPLICATION_STATUS_CHANGED, EventType.STAGE_CHANGED, EventType.INTERVIEW_CREATED, EventType.INTERVIEW_RESCHEDULED, EventType.INTERVIEW_CANCELLED, EventType.INTERVIEW_COMPLETED, EventType.INTERVIEW_NO_SHOW);
    private final WebhookConfigRepository endpointRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookPayloadMapper payloadMapper;

    @Override @Transactional
    public void enqueue(DomainEvent event) {
        if (event == null || !SUPPORTED.contains(event.getEventType()) || event.getUserId() == null) return;
        for (WebhookConfig endpoint : endpointRepository.findByStatusAndActiveTrue("ACTIVE")) {
            if (!Objects.equals(endpoint.getOwnerUserId(), event.getUserId()) || !subscribed(endpoint, event.getEventType())) continue;
            String deliveryId = UUID.randomUUID().toString();
            WebhookDelivery delivery = WebhookDelivery.builder().deliveryId(deliveryId).eventId(event.getEventId()).endpointId(endpoint.getId()).eventType(event.getEventType().name()).endpointConfigVersion(endpoint.getConfigVersion()).payload(payloadMapper.envelope(deliveryId, event.getEventId(), event.getEventType(), event.getOccurredAt(), event.getPayload())).status(WebhookDeliveryStatus.PENDING).attemptCount(0).maxAttempts(5).nextAttemptAt(LocalDateTime.now()).build();
            if (!deliveryRepository.existsByEventIdAndEndpointId(event.getEventId(), endpoint.getId())) {
                deliveryRepository.save(delivery);
            }
        }
    }

    private boolean subscribed(WebhookConfig endpoint, EventType type) {
        return Arrays.stream(Optional.ofNullable(endpoint.getEvents()).orElse("").split(",")).map(String::trim).anyMatch(type.name()::equals);
    }
}
