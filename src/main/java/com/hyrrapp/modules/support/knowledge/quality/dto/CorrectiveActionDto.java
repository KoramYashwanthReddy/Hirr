package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectiveActionDto {
    private String actionId;
    private String title;
    private String description;
    private String sourceType;
    private String sourceId;
    private String articleId;
    private String articleTitle;
    private String assignedOwner;
    private String priority;
    private LocalDateTime dueDate;
    private String status;
    private String resolutionNotes;
    private String verifiedBy;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}

