package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

@Builder
public record TimeseriesDataPointDto(
        String bucketLabel,
        String bucketStart,
        String bucketEnd,
        long totalOperations,
        long successfulOperations,
        long failedOperations,
        double successRate,
        long webhookDeliveries,
        long workflowExecutions,
        long eventBusEvents,
        long providerActivities,
        Double avgLatencyMs
) {
}
