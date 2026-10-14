package com.hyrrapp.modules.integration.health.dto;

import com.hyrrapp.modules.integration.health.model.HealthState;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record EventBusHealthDetailResponse(
        HealthState healthState,
        long pendingBacklogCount,
        long processingCount,
        Long oldestUnprocessedAgeSeconds,
        long processedWindow,
        long failedWindow,
        LocalDateTime lastEventOccurredAt
) {}
