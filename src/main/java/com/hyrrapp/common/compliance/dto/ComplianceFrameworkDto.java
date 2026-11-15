package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceFrameworkDto {
    private Long id;
    private String frameworkId;
    private String name;
    private String version;
    private String publisher;
    private String description;
    private Boolean isApplicable;
    private String applicabilityRationale;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}

