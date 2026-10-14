package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Builder
public record WebhookAnalyticsResponse(
        LocalDateTime from,
        LocalDateTime to,
        long totalAttempts,
        long uniqueDeliveries,
        long successfulDeliveries,
        long failedDeliveries,
        long pendingDeliveries,
        long retryAttempts,
        long deadLetterCount,
        double deliverySuccessRate,
        Double avgLatencyMs,
        Long minLatencyMs,
        Long maxLatencyMs,
        Double p50LatencyMs,
        Double p90LatencyMs,
        Double p95LatencyMs,
        List<WebhookDestinationMetricsDto> destinationBreakdown,
        Map<String, Long> failureCodeBreakdown
) {
}
