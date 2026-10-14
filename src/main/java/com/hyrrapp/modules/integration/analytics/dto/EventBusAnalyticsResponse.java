package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record EventBusAnalyticsResponse(
        LocalDateTime from,
        LocalDateTime to,
        long totalPublished,
        long totalProcessed,
        long totalPending,
        long totalFailed,
        long totalRetryAttempts,
        double processingSuccessRate,
        Double avgProcessingDelayMs,
        Long minProcessingDelayMs,
        Long maxProcessingDelayMs,
        Map<String, Long> eventTypeBreakdown,
        Map<String, Long> aggregateTypeBreakdown,
        Map<String, Long> statusBreakdown
) {
}
