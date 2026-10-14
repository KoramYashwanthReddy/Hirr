package com.hyrrapp.modules.integration.health.dto;

import com.hyrrapp.modules.integration.health.model.HealthState;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record IntegrationHealthDashboardResponse(
        HealthState overallHealth,
        int healthyCount,
        int degradedCount,
        int unhealthyCount,
        int disabledCount,
        int unknownCount,
        int windowMinutes,
        List<InstanceHealthDetailResponse> instances,
        List<WebhookHealthDetailResponse> webhooks,
        WorkflowHealthDetailResponse workflowHealth,
        EventBusHealthDetailResponse eventBusHealth,
        List<IntegrationHealthAlertDto> activeAlerts,
        LocalDateTime generatedAt
) {}
