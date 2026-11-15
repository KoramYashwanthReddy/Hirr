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
public class IncidentEvidenceDto {
    private Long id;
    private String evidenceId;
    private String incidentReference;
    private String evidenceType;
    private String source;
    private String description;
    private String sha256Digest;
    private String storageReference;
    private String sensitivityClassification;
    private String integrityStatus;
    private String collectedBy;
    private Instant collectedAt;
}

