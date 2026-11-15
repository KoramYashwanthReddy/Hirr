package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentServiceStatusResponse {

    private Long id;
    private Long incidentId;
    private String incidentReference;
    private String serviceName;
    private String serviceDisplayName;
    private String currentStatus;
    private String statusSummary;
    private String visibility;
    private LocalDateTime lastReportedAt;
    private String reportedByUserId;
    private String reportedByName;
    private Long communicationId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

