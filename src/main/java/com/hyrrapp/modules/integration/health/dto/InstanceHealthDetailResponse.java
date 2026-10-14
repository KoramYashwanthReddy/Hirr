package com.hyrrapp.modules.integration.health.dto;

import com.hyrrapp.modules.integration.health.model.HealthState;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record InstanceHealthDetailResponse(
        Long id,
        String instanceKey,
        String providerId,
        String name,
        IntegrationScope scope,
        Long companyId,
        Long userId,
        boolean enabled,
        IntegrationLifecycleState lifecycleState,
        HealthState healthState,
        String statusMessage,
        LocalDateTime lastHealthCheckedAt,
        String lastValidationStatus,
        String lastErrorSummary,
        Long latencyMs,
        Double recentErrorRate,
        boolean adapterSupportsLiveProbe
) {}
