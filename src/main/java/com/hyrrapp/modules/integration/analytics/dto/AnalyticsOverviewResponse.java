package com.hyrrapp.modules.integration.analytics.dto;

import com.hyrrapp.modules.integration.analytics.model.AnalyticsTimeInterval;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AnalyticsOverviewResponse(
        LocalDateTime from,
        LocalDateTime to,
        AnalyticsTimeInterval interval,
        String timezone,
        long totalOperations,
        long successfulOperations,
        long failedOperations,
        double overallSuccessRate,
        Double overallAvgLatencyMs,
        PeriodComparisonDto comparison,
        SubsystemMetricsDto webhooks,
        SubsystemMetricsDto workflows,
        SubsystemMetricsDto eventBus,
        SubsystemMetricsDto providerActivities
) {
}
