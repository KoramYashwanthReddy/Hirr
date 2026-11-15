package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationDashboardDto {
    private long totalRulesCount;
    private long publishedRulesCount;
    private long draftRulesCount;
    private long pausedRulesCount;
    private long totalExecutionsCount;
    private long successfulExecutionsCount;
    private long failedExecutionsCount;
    private long retryPendingExecutionsCount;
    private long recentEscalationsCount;
    private long rulesRequiringAttentionCount;
    private long dryRunsCount;
    private double averageDurationMs;
}

