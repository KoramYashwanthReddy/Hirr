package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewReportVersionResponse {

    private Long id;
    private Long reviewId;
    private Integer versionNumber;
    private String status; // DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, SUPERSEDED
    private String reportTitle;
    private String executiveSummary;
    private String incidentOverview;
    private String rootCauseAnalysis;
    private String impactSummary;
    private String responseEvaluation;
    private String whatWentWell;
    private String whatWentWrong;
    private String whereWeGotLucky;
    private String lessonsLearned;
    private String detectionEvaluation;
    private String containmentEvaluation;
    private String communicationEvaluation;
    private String technicalDetailsJson;
    private String recommendationsJson;
    private String changeLog;
    private String authoredByUserId;
    private String submittedByUserId;
    private LocalDateTime submittedAt;
    private String approvedByUserId;
    private LocalDateTime approvedAt;
    private String approvalNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

