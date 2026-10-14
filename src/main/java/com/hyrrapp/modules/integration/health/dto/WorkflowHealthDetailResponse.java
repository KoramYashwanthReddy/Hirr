package com.hyrrapp.modules.integration.health.dto;

import com.hyrrapp.modules.integration.health.model.HealthState;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record WorkflowHealthDetailResponse(
        int totalWorkflows,
        int activeWorkflows,
        int pausedWorkflows,
        HealthState healthState,
        long totalExecutionsWindow,
        long successfulExecutionsWindow,
        long failedExecutionsWindow,
        double successRate,
        long stalledExecutionsCount,
        long retryExhaustedCount,
        LocalDateTime lastExecutionAt
) {}
