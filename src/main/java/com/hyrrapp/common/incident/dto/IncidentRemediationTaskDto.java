package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentRemediationTaskDto {
    private Long id;
    private String taskId;
    private String incidentReference;
    private String title;
    private String description;
    private String status;
    private String assignedOwner;
    private String verificationEvidence;
    private String createdBy;
    private Instant createdAt;
    private Instant completedAt;
}

