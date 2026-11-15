package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentResponse {

    private Long id;
    private String incidentReference;
    private String title;
    private String summary;
    private String category;
    private String severity;
    private String priority;
    private String status;
    private String severityJustification;

    private LocalDateTime declaredAt;
    private String declaredById;
    private String declaredByName;
    private String declaredByRole;

    private String incidentCommanderId;
    private String incidentCommanderName;
    private LocalDateTime incidentCommanderAssignedAt;

    private String originatingCaseId;
    private String originatingCaseReference;
    private String affectedService;

    private long linkedCaseCount;
    private long openTaskCount;

    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

