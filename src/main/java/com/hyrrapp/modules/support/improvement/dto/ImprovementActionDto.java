package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImprovementActionDto {
    private String actionId;
    private String planId;
    private String objectiveId;
    private String title;
    private String description;
    private Long assignedOwnerId;
    private LocalDate dueDate;
    private String priority;
    private String status;
    private String blockReason;
    private String completionNotes;
    private String completionEvidence;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

