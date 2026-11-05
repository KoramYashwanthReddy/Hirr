package com.hyrrapp.search.matchexplanation;

import com.hyrrapp.search.eligibility.JobEligibilityRequirementDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for candidate match explanation and scoring (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateMatchExplanationRequest {

    private Long candidateId;
    private Long jobId;

    // Optional metadata overrides if candidate / job are evaluated in-memory
    private String candidateName;
    private Double candidateExperienceYears;
    private String candidateLocation;
    private List<String> candidateWorkModes;
    private List<String> candidateEmploymentTypes;

    private JobEligibilityRequirementDto inlineRequirements;
}

