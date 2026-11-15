package com.hyrrapp.common.processing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessingSummaryDto {
    private long totalJobs;
    private long queuedJobs;
    private long claimedJobs;
    private long runningJobs;
    private long retryWaitJobs;
    private long succeededJobs;
    private long failedPermanentlyJobs;
    private long deadLetteredJobs;
    private long cancelledJobs;
    private long pendingOutboxEvents;
    private long publishedOutboxEvents;
    private long activeScheduledLocks;
    private Map<String, Long> statusBreakdown;
    private Map<String, Long> failureBreakdown;
}

