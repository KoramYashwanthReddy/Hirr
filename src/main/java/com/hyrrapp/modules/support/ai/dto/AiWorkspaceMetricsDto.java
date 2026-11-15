package com.hyrrapp.modules.support.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiWorkspaceMetricsDto {
    private boolean isAiEnabledGlobally;
    private String primaryProviderId;
    private String primaryModelIdentifier;
    private long totalProvidersConfigured;
    private long activeProvidersCount;
    private long totalRequestsExecuted;
    private long successfulRequestsCount;
    private long rejectedPrivacyCount;
    private long fallbackRequestsCount;
    private long failedRequestsCount;
    private long totalTokensProcessed;
    private double averageLatencyMs;
    private Map<String, Long> statusBreakdown;
    private Map<String, Long> operationBreakdown;
    private Map<String, Long> providerBreakdown;
}

