package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentAssignmentHistoryResponse {

    private Long id;
    private Long incidentId;
    private String previousCommanderId;
    private String previousCommanderName;
    private String newCommanderId;
    private String newCommanderName;
    private String assignmentRole;
    private String assignmentReason;
    private String assignedById;
    private String assignedByName;
    private LocalDateTime assignedAt;
}

