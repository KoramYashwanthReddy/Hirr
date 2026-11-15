package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectiveActionResponse {

    private Long actionId;
    private String actionReference;
    private Long problemId;
    private String title;
    private String description;
    private String category;
    private String ownerId;
    private String ownerName;
    private String responsibleTeam;
    private String priority;
    private String status;
    private LocalDate targetDate;
    private String relatedHandoffId;
    private String blockers;
    private String completionNotes;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
