package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentResponseRequestResponse {

    private Long id;
    private String requestReference;
    private Long incidentId;
    private String incidentReference;
    private Long departmentParticipationId;
    private String departmentName;
    private String title;
    private String description;
    private String priority;
    private String status;
    private String requestingUserId;
    private String requestingUserName;
    private String assignedToId;
    private String assignedToName;
    private String assignedToEmail;
    private String blockerReason;
    private String responseSummary;
    private LocalDateTime dueAt;
    private LocalDateTime completedAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<Long> prerequisiteRequestIds;
    private List<Long> dependentRequestIds;
}

