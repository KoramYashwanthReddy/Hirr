package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record ProviderUsageAnalyticsResponse(
        LocalDateTime from,
        LocalDateTime to,
        int totalConfiguredInstances,
        int activeInstances,
        long totalActivities,
        List<ProviderUsageDto> providers,
        AiUsageSummaryDto aiUsageSummary
) {
}
