package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceVerificationResultDto {
    private Long id;
    private String resultId;
    private String assessmentId;
    private String controlId;
    private String outcome;
    private String executionNotes;
    private Integer durationMs;
    private String evidenceId;
    private Instant verifiedAt;
}

