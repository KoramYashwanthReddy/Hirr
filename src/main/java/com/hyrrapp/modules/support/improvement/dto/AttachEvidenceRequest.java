package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttachEvidenceRequest {

    private String objectiveId;

    @NotBlank(message = "sourceModule is required")
    private String sourceModule; // MODULE_88_QUALITY, MODULE_89_CX, SUPPORT_TICKETS

    @NotBlank(message = "sourceEntityType is required")
    private String sourceEntityType; // QUALITY_REVIEW, AGENT_SCORECARD, FEEDBACK_RESPONSE, REPEAT_CONTACT

    @NotBlank(message = "sourceEntityId is required")
    private String sourceEntityId;

    private String evidenceSummary;

    private String metricName;

    private BigDecimal metricValue;

    private LocalDateTime measurementDate;

    private String accessRestriction; // CONFIDENTIAL, RESTRICTED, TEAM
}

