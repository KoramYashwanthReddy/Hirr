package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentParticipationResponse {

    private Long id;
    private Long incidentId;
    private String incidentReference;
    private String departmentId;
    private String departmentName;
    private String coordinatorId;
    private String coordinatorName;
    private String coordinatorEmail;
    private String status;
    private String assignedResponsibilities;
    private String requestedContribution;
    private String requestedById;
    private String requestedByName;
    private String internalNotes;
    private LocalDateTime requestedAt;
    private LocalDateTime acknowledgedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

