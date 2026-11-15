package com.hyrrapp.common.compliance.dto;

import lombok.Data;

@Data
public class CreateComplianceExceptionRequest {
    private String controlId;
    private String gapId;
    private String reason;
    private String compensatingControls;
    private String residualRisk; // LOW, MEDIUM, HIGH
    private Integer durationDays; // default 90 days
}

