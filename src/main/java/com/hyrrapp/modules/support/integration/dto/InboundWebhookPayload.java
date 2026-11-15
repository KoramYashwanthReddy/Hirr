package com.hyrrapp.modules.support.integration.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundWebhookPayload {

    @NotBlank(message = "eventId is required")
    private String eventId;

    @NotBlank(message = "eventType is required")
    private String eventType;

    private String contractVersion;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private Map<String, Object> payload;
}

