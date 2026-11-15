package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceRequirementDto {
    private Long id;
    private String requirementId;
    private String frameworkId;
    private String category;
    private String title;
    private String description;
    private Instant createdAt;
}

