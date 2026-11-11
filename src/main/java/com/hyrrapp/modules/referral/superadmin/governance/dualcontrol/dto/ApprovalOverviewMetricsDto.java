package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Metric summary counters for the approval workspace dashboard.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalOverviewMetricsDto {

    private long totalRequests;
    private long pendingApprovalCount;
    private long awaitingMyDecisionCount;
    private long approvedAwaitingExecutionCount;
    private long executedSuccessfullyCount;
    private long executionFailedCount;
    private long rejectedCount;
    private long cancelledCount;
    private long expiredCount;
}

