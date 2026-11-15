package com.hyrrapp.modules.support.job.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobOperationsDashboardDto {
    private long totalJobs;
    private long queuedCount;
    private long processingCount;
    private long retryWaitCount;
    private long succeededCount;
    private long failedCount;
    private long deadLetterCount;
    private long cancelledCount;
    private double successRatePercent;
    private Map<String, Long> jobsByType;
    private Map<String, Long> jobsByStatus;
    private Map<String, Long> failuresByCategory;
}

