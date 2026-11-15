package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecurityIncidentDto {

    private Long id;
    private String incidentReference;
    private String title;
    private String description;
    private String category;
    private String severity;
    private String priority;
    private String status;
    private String detectionSource;
    private OffsetDateTime detectionTimestamp;
    private String reportedBy;
    private String assignedInvestigator;
    private String incidentOwner;
    private String affectedSystems;
    private String affectedResources;
    private Long companyId;
    private String impactAssessment;
    private String rootCauseSummary;
    private String resolutionSummary;
    private String falsePositiveReason;
    private String relatedAuditEventId;
    private OffsetDateTime closedAt;
    private String closedBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

