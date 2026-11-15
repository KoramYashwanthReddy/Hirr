package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyOnboardingMilestoneDto {
    private String milestoneId;
    private String onboardingId;
    private String templateMilestoneId;
    private String title;
    private String description;
    private Integer displayOrder;
    private Boolean requiredFlag;
    private String status; // NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, SKIPPED
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private LocalDateTime targetDate;
    private boolean isOverdue;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String completionNotes;
    private String blockerDetails;
    private String exceptionReason;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

