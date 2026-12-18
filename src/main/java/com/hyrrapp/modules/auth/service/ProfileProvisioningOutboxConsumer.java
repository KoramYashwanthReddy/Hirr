package com.hyrrapp.modules.auth.service;

import com.hyrrapp.common.communication.InternalRestClientFactory;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Delivers profile initialization only from the committed shared transactional outbox. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProfileProvisioningOutboxConsumer {

    private final InternalRestClientFactory clientFactory;

    @EventListener
    public void onOutboxEvent(DomainEvent event) {
        if (event == null || event.getEventType() != EventType.PROFILE_INITIALIZATION_REQUESTED) return;
        Long userId = event.getUserId() != null ? event.getUserId() : event.getAggregateId();
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Profile initialization event is missing its user ID");
        }

        Map<String, Object> payload = event.getPayload();
        clientFactory.createClient("profile").post()
                .uri("/internal/v1/profile/users/{userId}/init", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", "profile-init:user:" + userId)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
        log.info("Profile initialization delivered for userId={} eventId={}", userId, event.getEventId());
    }
}
