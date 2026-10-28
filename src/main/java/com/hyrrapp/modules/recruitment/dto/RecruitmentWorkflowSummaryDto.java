package com.hyrrapp.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentWorkflowSummaryDto {

    private long totalApplications;
    private long pendingScreening;
    private long completedScreening;
    private long inInterview;
    private long awaitingDecision;
    private long pendingApproval;
    private long approvedOffers;
    private long rejectedCount;
    private long activeAssignmentsCount;
    private long overdueTasksCount;
}
