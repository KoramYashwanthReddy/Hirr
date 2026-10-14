package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Builder
public record WorkflowAnalyticsResponse(
        LocalDateTime from,
        LocalDateTime to,
        long totalExecutions,
        long successfulExecutions,
        long failedExecutions,
        long pendingExecutions,
        long totalRetryAttempts,
        double successRate,
        Double avgDurationMs,
        Long minDurationMs,
        Long maxDurationMs,
        List<WorkflowRuleMetricsDto> workflowBreakdown,
        Map<String, Long> actionTypeBreakdown,
        Map<String, Long> statusBreakdown
) {
}
