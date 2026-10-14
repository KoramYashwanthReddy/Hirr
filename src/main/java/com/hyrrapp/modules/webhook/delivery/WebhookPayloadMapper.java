package com.hyrrapp.modules.webhook.delivery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.enums.EventType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Component @RequiredArgsConstructor
public class WebhookPayloadMapper {
    private static final int MAX_PAYLOAD_BYTES = 256 * 1024;
    private static final Set<String> ALLOWED = Set.of("applicationId", "jobId", "jobTitle", "companyId", "status", "oldStatus", "newStatus", "stage", "oldStage", "newStage", "interviewId", "scheduledAt", "previousScheduledAt", "reason", "userId", "userEmail", "candidateName", "createdAt");
    private final ObjectMapper objectMapper;

    public String envelope(String deliveryId, String eventId, EventType type, LocalDateTime occurredAt, Map<String, Object> source) {
        Map<String, Object> data = new TreeMap<>();
        source.forEach((key, value) -> { if (ALLOWED.contains(key)) data.put(key, safe(value)); });
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("id", eventId); envelope.put("delivery_id", deliveryId); envelope.put("type", type.name());
        envelope.put("schema_version", "1");
        envelope.put("created_at", occurredAt.atOffset(ZoneOffset.UTC).toInstant().toString());
        envelope.put("data", data);
        try {
            String json = objectMapper.writeValueAsString(envelope);
            if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_PAYLOAD_BYTES) throw new IllegalArgumentException("Webhook payload exceeds 256 KiB");
            return json;
        } catch (Exception ex) { throw new IllegalArgumentException("Webhook payload cannot be serialized", ex); }
    }

    private Object safe(Object value) {
        if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean) return value;
        if (value instanceof Enum<?> e) return e.name();
        if (value instanceof Collection<?> c) return c.stream().limit(50).map(this::safe).toList();
        if (value instanceof Map<?, ?> m) { Map<String,Object> out = new TreeMap<>(); m.forEach((k,v) -> { if (k != null && ALLOWED.contains(k.toString())) out.put(k.toString(), safe(v)); }); return out; }
        return String.valueOf(value);
    }
}
