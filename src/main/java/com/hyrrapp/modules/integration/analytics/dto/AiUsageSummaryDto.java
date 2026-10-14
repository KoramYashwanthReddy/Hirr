package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

@Builder
public record AiUsageSummaryDto(
        String providerId,
        boolean configured,
        boolean enabled,
        long totalRequests,
        boolean tokenTrackingAvailable,
        Long tokensUsed,
        Double estimatedCostUsd,
        String measurementNotice
) {
}
