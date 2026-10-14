package com.hyrrapp.modules.webhook.dto;

import java.time.LocalDateTime;
import java.util.Set;

public record WebhookEndpointResponse(
        Long id,
        String name,
        String description,
        String url,
        Set<String> events,
        String status,
        boolean secretConfigured,
        Integer configVersion,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String signingSecret
) {}
