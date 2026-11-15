package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class ComplianceExceptionDto {
    private Long id;
    private String exceptionId;
    private String gapId;
    private String controlId;
    private String reason;
    private String compensatingControls;
    private String residualRisk;
    private String approvedBy;
    private Instant expiresAt;
    private Boolean isActive;
    private Instant createdAt;
}

