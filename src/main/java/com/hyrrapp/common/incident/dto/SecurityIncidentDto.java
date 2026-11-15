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
public class SecurityIncidentDto {
    private Long id;
    private String incidentReference;
    private String title;
    private String description;
    private String category;
    private String severity;
    private String confidenceLevel;
    private String status;
    private String detectionSource;
    private String detectionFingerprint;
    private Integer occurrenceCount;
    private Long companyId;
    private String reportedBy;
    private String assignedOwner;
    private String incidentResponseTeam;
    private String affectedServices;
    private String affectedTenants;
    private String affectedDataCategories;
    private String containmentStatus;
    private String remediationStatus;
    private String breachStatus;
    private String resolutionSummary;
    private String closureReason;
    private Instant closedAt;
    private String closedBy;
    private String postIncidentReviewStatus;
    private Instant firstObservedAt;
    private Instant lastObservedAt;
    private Instant createdAt;
    private Instant updatedAt;
}

