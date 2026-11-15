package com.hyrrapp.common.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowVerificationSummaryDto {
    private long totalRuns;
    private long successfulRuns;
    private long failedRuns;
    private long totalWorkflowsVerified;
    private double passRate;
    private long verifiedRolesCount;
    private String latestRunStatus;
    private String latestRunId;
}

