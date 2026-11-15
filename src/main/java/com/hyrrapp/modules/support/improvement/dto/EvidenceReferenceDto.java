package com.hyrrapp.modules.support.improvement.dto;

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
public class EvidenceReferenceDto {
    private String evidenceId;
    private String planId;
    private String objectiveId;
    private String sourceModule; // MODULE_88_QUALITY, MODULE_89_CX, SUPPORT_TICKETS
    private String sourceEntityType; // QUALITY_REVIEW, AGENT_SCORECARD, FEEDBACK_RESPONSE, REPEAT_CONTACT
    private String sourceEntityId;
    private String evidenceSummary;
    private String metricName;
    private BigDecimal metricValue;
    private LocalDateTime measurementDate;
    private String accessRestriction;
    private Long recordedById;
    private LocalDateTime createdAt;
}

