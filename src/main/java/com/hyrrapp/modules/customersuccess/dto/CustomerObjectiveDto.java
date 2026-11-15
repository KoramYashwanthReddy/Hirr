package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerObjectiveDto {
    private String objectiveId;
    private String relationshipId;
    private Long companyId;
    private String title;
    private String description;
    private String status; // NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED
    private String priority; // LOW, NORMAL, HIGH, CRITICAL
    private LocalDateTime targetDate;
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private String completionNotes;
    private LocalDateTime completedAt;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

