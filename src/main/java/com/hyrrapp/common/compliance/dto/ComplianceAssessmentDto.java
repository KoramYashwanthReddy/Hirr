package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
public class ComplianceAssessmentDto {
    private Long id;
    private String assessmentId;
    private String frameworkId;
    private String scope;
    private Integer totalControlsEvaluated;
    private Integer passedControlsCount;
    private Integer failedControlsCount;
    private Integer inconclusiveControlsCount;
    private BigDecimal complianceScore;
    private String status;
    private String executedBy;
    private Instant executedAt;
}

