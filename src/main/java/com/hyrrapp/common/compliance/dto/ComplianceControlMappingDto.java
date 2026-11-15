package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceControlMappingDto {
    private Long id;
    private String mappingId;
    private String requirementId;
    private String controlId;
    private String mappingRationale;
    private Instant createdAt;
}

