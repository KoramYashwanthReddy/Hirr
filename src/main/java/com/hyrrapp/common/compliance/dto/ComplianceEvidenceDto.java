package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceEvidenceDto {
    private Long id;
    private String evidenceId;
    private String evidenceType;
    private String controlId;
    private String sourceSystem;
    private String contentSummary;
    private String sha256Checksum;
    private String freshnessState;
    private Instant expiresAt;
    private Instant collectedAt;
}

