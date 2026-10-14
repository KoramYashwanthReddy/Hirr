package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

@Builder
public record WorkflowRuleMetricsDto(
        Long ruleId,
        String ruleName,
        String eventType,
        String actionType,
        boolean enabled,
        long totalExecutions,
        long successfulExecutions,
        long failedExecutions,
        long retryAttempts,
        double successRate,
        Double avgDurationMs
) {
}
