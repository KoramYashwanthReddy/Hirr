package com.hyrrapp.modules.recruitment.jobs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentJobMetricsDto {

    private long pendingCount;
    private long runningCount;
    private long retryWaitCount;
    private long scheduledCount;
    private long succeededCount;
    private long failedCount;
    private long deadLetterCount;
    private long cancelledCount;

    // Orchestration live counters
    private long jobsClaimedTotal;
    private long jobsCompletedSuccessTotal;
    private long jobsFailedTotal;
    private long jobsRetriedTotal;
    private long jobsDeadLetterTotal;
    private long staleClaimsRecoveredTotal;
}

