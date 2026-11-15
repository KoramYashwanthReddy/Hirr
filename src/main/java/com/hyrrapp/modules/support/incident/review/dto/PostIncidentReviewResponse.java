package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostIncidentReviewResponse {

    private Long id;
    private String reviewReference;
    private Long incidentId;
    private String incidentReference;
    private String severitySnapshot;
    private String title;
    private String summary;
    private String scopeDescription;
    private String status; // INITIATED, INVESTIGATING, REPORT_DRAFT, PENDING_APPROVAL, APPROVED, ACTIONS_IN_PROGRESS, COMPLETED, BLOCKED, REJECTED, CANCELLED
    private String reviewLeadUserId;
    private String reviewLeadName;
    private String reviewLeadEmail;
    private LocalDateTime targetCompletionDate;
    private LocalDateTime meetingScheduledAt;
    private LocalDateTime meetingConductedAt;
    private String meetingNotes;
    private String executiveSummary;
    private LocalDateTime closedAt;
    private String closedByUserId;
    private String closureSummary;
    private Long findingCount;
    private Long actionCount;
    private Long openActionCount;
    private Long participantCount;
    private String latestReportStatus;
    private Integer latestReportVersion;
    private String createdByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

