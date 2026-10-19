package com.hyrrapp.modules.recommendation.scheduler.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Operational metrics and health indicators for background recommendation task processing.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationSchedulerMetricsDto {

    private boolean schedulerEnabled;
    private long totalQueued;
    private long totalRunning;
    private long totalRetryWait;
    private long totalCompleted;
    private long totalFailed;
    private long totalCancelled;

    private int workerPoolCoreSize;
    private int workerPoolMaxSize;
    private int workerPoolQueueCapacity;

    private LocalDateTime timestamp;
}
