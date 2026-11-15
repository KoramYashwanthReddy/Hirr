package com.hyrrapp.modules.support.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonitoringDashboardMetricsDto {
    private long totalExecutions;
    private long successfulExecutions;
    private long failedExecutions;
    private long runningExecutions;
    private long pendingExecutions;
    private long retryWaitingExecutions;
    private long deadLetteredExecutions;
    private double failureRatePercent;
    private long medianDurationMs;
    private Map<String, Long> mostCommonFailures;
    private Map<String, Long> executionsBySource;
    private Map<String, Long> executionsByStatus;
    private long activeInvestigationsCount;
    private Map<String, Boolean> sourceAvailability;
}

