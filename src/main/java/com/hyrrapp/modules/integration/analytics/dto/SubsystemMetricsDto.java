package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

@Builder
public record SubsystemMetricsDto(
        long totalCount,
        long successCount,
        long failureCount,
        double successRate,
        Double avgLatencyMs
) {
}
