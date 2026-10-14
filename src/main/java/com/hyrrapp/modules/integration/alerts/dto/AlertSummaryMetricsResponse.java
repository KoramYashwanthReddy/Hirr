package com.hyrrapp.modules.integration.alerts.dto;

import lombok.Builder;

@Builder
public record AlertSummaryMetricsResponse(
        long totalActive,
        long criticalCount,
        long errorCount,
        long warningCount,
        long acknowledgedCount,
        long resolved24hCount
) {}
