package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerFollowUpActivityDto {
    private String activityId;
    private String relationshipId;
    private Long companyId;
    private String title;
    private String description;
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private LocalDateTime dueDate;
    private String priority; // LOW, NORMAL, HIGH, CRITICAL
    private String status; // OPEN, IN_PROGRESS, COMPLETED, CANCELLED
    private boolean isOverdue;
    private String relatedObjectiveId;
    private String relatedInteractionId;
    private String completionNotes;
    private LocalDateTime completedAt;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

