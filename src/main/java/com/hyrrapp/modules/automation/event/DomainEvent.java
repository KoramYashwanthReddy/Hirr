package com.hyrrapp.modules.automation.event;

import com.hyrrapp.modules.automation.enums.EventType;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Getter
@ToString
@Builder
public class DomainEvent {

    @Builder.Default
    private final String eventId = UUID.randomUUID().toString();

    private final EventType eventType;

    private final String aggregateType;

    private final Long aggregateId;

    private final Long userId;

    private final String tenantId;

    private final String correlationId;

    private final String causationId;

    @Builder.Default
    private final Integer eventVersion = 1;

    private final Long aggregateVersion;

    @Builder.Default
    private final LocalDateTime occurredAt = LocalDateTime.now();

    @Builder.Default
    private final LocalDateTime availableAt = LocalDateTime.now();

    @Builder.Default
    private final Map<String, Object> payload = new HashMap<>();

    public Map<String, Object> getPayload() {
        return payload != null ? Collections.unmodifiableMap(payload) : Collections.emptyMap();
    }
}
