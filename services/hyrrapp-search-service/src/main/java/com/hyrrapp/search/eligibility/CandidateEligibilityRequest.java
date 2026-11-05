package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Incoming request payload for single candidate eligibility evaluation (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateEligibilityRequest {
    private Long candidateId;
    private Long jobId;

    // Optional inline overrides / raw evaluation data
    private String candidateName;
    private Double candidateExperienceYears;
    @Builder.Default
    private List<EmploymentPeriodDto> employmentHistory = new ArrayList<>();
    @Builder.Default
    private List<CandidateEducationInputDto> educations = new ArrayList<>();
    @Builder.Default
    private List<CandidateCertificationInputDto> certifications = new ArrayList<>();
    private String candidateLocation;
    @Builder.Default
    private List<String> candidateWorkModes = new ArrayList<>();
    @Builder.Default
    private List<String> candidateEmploymentTypes = new ArrayList<>();

    // Optional inline job requirement criteria
    private JobEligibilityRequirementDto jobRequirements;
}

