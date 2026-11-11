package com.hyrrapp.modules.referral.workers.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Execution summary for a coordinated background worker run (Module 93).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkerExecutionSummaryDto {
    private String workerType;
    private String taskKey;
    private boolean leaderAcquired;
    private int processedCount;
    private int succeededCount;
    private int skippedCount;
    private int failedCount;
    private long executionDurationMs;
    private LocalDateTime executedAt;
    private List<String> details;
}

