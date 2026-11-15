package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentTaskResponse {

    private Long id;
    private String taskReference;
    private Long incidentId;
    private String title;
    private String description;
    private String status;
    private String priority;
    private String assignedToId;
    private String assignedToName;
    private String assignedTeam;
    private LocalDateTime dueAt;
    private String completionNotes;
    private String createdById;
    private String createdByName;
    private String completedById;
    private String completedByName;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
}

