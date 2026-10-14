package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record ProviderUsageDto(
        Long instanceId,
        String instanceName,
        String providerId,
        String providerName,
        String category,
        String lifecycleState,
        boolean enabled,
        long totalActivities,
        LocalDateTime lastActivityAt
) {
}
