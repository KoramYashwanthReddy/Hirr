package com.hyrrapp.modules.recommendation.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload to evaluate deterministic relevance score for a candidate against a target job requisition (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelevanceScoreEvaluationRequest {

    private Long candidateId;

    @NotNull(message = "Job ID is required")
    private Long jobId;

    // Optional override parameters for simulation / test scenarios
    private List<String> candidateSkills;
    private Double candidateExperienceYears;
    private String candidateLocation;
    private String candidateWorkModePreference;
    private String candidateEmploymentTypePreference;
}

