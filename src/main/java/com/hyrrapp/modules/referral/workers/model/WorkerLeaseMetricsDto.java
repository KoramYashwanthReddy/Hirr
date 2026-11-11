package com.hyrrapp.modules.referral.workers.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Operational telemetry metrics for background worker leases and recovery (Module 93).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkerLeaseMetricsDto {
    private long readyCount;
    private long claimedCount;
    private long succeededCount;
    private long retryWaitCount;
    private long deadLetterCount;
    private long suspendedCount;
    private long totalRecoveredLeases;
    private String activeInstanceId;
}

