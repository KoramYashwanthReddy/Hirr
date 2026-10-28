package com.hyrrapp.modules.hiringmanager.dto;

import lombok.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionDashboardDto {

    private long totalRequisitions;
    private long myOpenRequisitions;
    private long draftRequisitions;
    private long awaitingApproval;
    private long changesRequested;
    private long approvedRequisitions;
    private long publishedJobs;
    private long targetHiringDateApproaching;

    // Legacy interview and candidate pipeline counts scoped to company
    private long openPositions;
    private long pendingReviews;
    private long totalInterviews;
    private long totalCandidates;
    private Map<String, Long> pipeline;
}
