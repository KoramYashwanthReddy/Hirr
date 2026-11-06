package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProcessingOverviewMetricsDto {
    private long totalJobsCount;
    private long queuedJobsCount;
    private long runningJobsCount;
    private long completedJobsCount;
    private long failedJobsCount;
    private long retryWaitJobsCount;
    private long cancelledJobsCount;
    private double successRatePercentage;
    private double failureRatePercentage;
    private long averageDurationMs;
    private long recoverableFailuresCount;
    private long staleJobsCount;
    private long recentActivityCount;
    private String subsystemHealthStatus;
}

