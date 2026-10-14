package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

@Builder
public record WebhookDestinationMetricsDto(
        Long endpointId,
        String endpointName,
        String targetUrl,
        boolean active,
        long totalAttempts,
        long uniqueDeliveries,
        long successfulDeliveries,
        long failedDeliveries,
        long pendingDeliveries,
        long deadLetters,
        double successRate,
        Double avgLatencyMs
) {
}
