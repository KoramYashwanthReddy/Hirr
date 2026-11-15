package com.hyrrapp.modules.candidate.matching;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Standardized Candidate-to-Job Matching Input Model for Module 21.
 * Serves as the authoritative, normalized input contract comparing candidate data
 * against job requirements.
 *
 * NOTE: This DTO strictly isolates and prepares matched vs missing requirements
 * WITHOUT calculating arbitrary scores or fabricating missing candidate evidence.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateJobMatchingInputDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long candidateId;
    private Long jobId;

    // Candidate profile view (privacy-safe, matching-relevant attributes only)
    private CandidateMatchingProfileDto candidateProfile;

    // Job requirements view
    private JobMatchingRequirementsDto jobRequirements;

    // Skill comparison breakdown
    @Builder.Default
    private List<String> matchingMandatorySkills = new ArrayList<>();
    @Builder.Default
    private List<String> missingMandatorySkills = new ArrayList<>();
    @Builder.Default
    private List<String> matchingPreferredSkills = new ArrayList<>();
    @Builder.Default
    private List<String> missingPreferredSkills = new ArrayList<>();

    // Experience comparison
    private Double candidateExperienceYears;
    private Integer jobMinExperienceYears;
    private Integer jobMaxExperienceYears;
    private Boolean meetsMinExperience;
    private Boolean exceedsMaxExperience;
    private Boolean fresherEligibleMatch;
    private Double experienceDeltaYears; // Positive means surplus, negative means deficit relative to min

    // Education & Qualification comparison
    private String candidateHighestEducationLevel;
    private String jobRequiredEducationLevel;
    private Boolean meetsEducationRequirement;
    @Builder.Default
    private List<String> matchedDegrees = new ArrayList<>();

    // Certification comparison
    @Builder.Default
    private List<String> matchingCertifications = new ArrayList<>();
    @Builder.Default
    private List<String> missingMandatoryCertifications = new ArrayList<>();
    @Builder.Default
    private List<String> missingPreferredCertifications = new ArrayList<>();

    // Completeness & Ambiguity Tracking
    @Builder.Default
    private List<String> missingInputFactors = new ArrayList<>();
    private Boolean isSufficientForDeterministicMatching;
    private String dataReadinessSummary;
}

