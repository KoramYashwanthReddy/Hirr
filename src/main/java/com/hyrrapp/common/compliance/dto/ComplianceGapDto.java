package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceGapDto {
    private Long id;
    private String gapId;
    private String controlId;
    private String requirementId;
    private String title;
    private String description;
    private String severity;
    private String status;
    private String assignedOwner;
    private Instant targetRemediationDate;
    private Instant createdAt;
}

