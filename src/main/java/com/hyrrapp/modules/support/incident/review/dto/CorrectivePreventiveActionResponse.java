package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectivePreventiveActionResponse {

    private Long id;
    private Long reviewId;
    private Long findingId;
    private String findingReference;
    private String actionReference;
    private String actionType; // CORRECTIVE, PREVENTIVE, DETECTION_IMPROVEMENT, MITIGATION_IMPROVEMENT, PROCESS_IMPROVEMENT
    private String title;
    private String description;
    private String rationale;
    private String priority; // LOW, MEDIUM, HIGH, CRITICAL
    private Boolean isMandatoryForReviewClosure;
    private String targetDepartment;
    private String ownerUserId;
    private String ownerName;
    private String ownerEmail;
    private LocalDateTime dueDate;
    private String trackingTicketUrl;
    private String status; // PENDING_ASSIGNMENT, IN_PROGRESS, BLOCKED, COMPLETED_PENDING_VERIFICATION, VERIFIED_EFFECTIVE, REWORK_REQUIRED, CANCELLED
    private String blockerReason;
    private String implementationNotes;
    private String evidenceOfCompletion;
    private LocalDateTime completedAt;
    private String verifiedByUserId;
    private LocalDateTime verifiedAt;
    private String effectiveness; // EFFECTIVE, PARTIALLY_EFFECTIVE, INEFFECTIVE, NOT_YET_VERIFIED, NOT_APPLICABLE
    private String verificationNotes;
    private Boolean requiresRework;
    private String reworkGuidance;
    private Boolean isOverdue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

