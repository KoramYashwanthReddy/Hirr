package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AnalyticsExportItemDto(
        LocalDateTime timestamp,
        String category,
        String operation,
        String resourceIdentifier,
        String status,
        Double durationMs,
        Integer attemptCount,
        String failureReason
) {
}
