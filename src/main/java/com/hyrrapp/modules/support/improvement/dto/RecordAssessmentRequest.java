package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordAssessmentRequest {

    @NotBlank(message = "assessmentPeriod is required")
    private String assessmentPeriod;

    private String baselineSummary;

    private String observedResultSummary;

    @NotBlank(message = "overallOutcome is required")
    private String overallOutcome; // ACHIEVED, PARTIALLY_ACHIEVED, NOT_ACHIEVED, INSUFFICIENT_DATA, NOT_APPLICABLE

    @NotBlank(message = "explanation is required")
    private String explanation;

    private String limitations;

    private String followUpRecommendation;
}

