package com.hyrrapp.modules.integration.health.dto;

import com.hyrrapp.modules.integration.health.model.HealthState;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record WebhookHealthDetailResponse(
        Long endpointId,
        String endpointName,
        String url,
        boolean active,
        String status,
        HealthState healthState,
        long totalDeliveriesWindow,
        long succeededDeliveriesWindow,
        long failedDeliveriesWindow,
        long retryingDeliveriesWindow,
        double successRate,
        long pendingDeliveriesCount,
        Long oldestPendingAgeSeconds,
        long deadLetterCount,
        LocalDateTime lastTriggeredAt,
        String lastFailureReason
) {}
