package com.hyrrapp.modules.support.integration.contract;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventEnvelopeDto {
    private String eventId;
    private String eventType;
    private String eventVersion;
    private String contractVersion;
    private Instant occurredAt;
    private String correlationId;
    private Long tenantId;
    private Map<String, Object> payload;
}

