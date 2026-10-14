package com.hyrrapp.modules.webhook.delivery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.enums.EventType;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WebhookPayloadMapperTest {
    @Test void createsVersionedStableEnvelopeAndOmitsUnknownFields() {
        String json = new WebhookPayloadMapper(new ObjectMapper()).envelope("d-1", "e-1", EventType.APPLICATION_CREATED, LocalDateTime.of(2026, 1, 2, 3, 4), Map.of("applicationId", 7, "secret", "never"));
        assertTrue(json.contains("\"schema_version\":\"1\""));
        assertTrue(json.contains("\"applicationId\":7"));
        assertFalse(json.contains("secret"));
    }
}
