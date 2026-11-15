package com.hyrrapp.modules.support.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotUsageMetricsDto {
    private String companyId;
    private long totalOperations;
    private long successfulOperations;
    private long fallbackOperations;
    private long rejectedOperations;
    private long failedOperations;
    private long promptInjectionsBlocked;
    private long redactionsAppliedCount;
    private long totalPromptTokens;
    private long totalCompletionTokens;
    private BigDecimal totalEstimatedCostUsd;
    private double averageLatencyMs;
    private int userRequestsLastMinute;
    private int maxUserRequestsPerMinute;
    private int tenantRequestsLastHour;
    private int maxTenantRequestsPerHour;
    private Map<String, Object> providerHealth;
    private Map<String, Long> failureBreakdown;
    private List<Map<String, Object>> recentEvents;
}

