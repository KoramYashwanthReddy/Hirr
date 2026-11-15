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
 * Standardized Canonical Job Matching Requirements for Module 21.
 * Distills authoritative job requirements established in Modules 16–20
 * into a matching-ready requirement profile.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobMatchingRequirementsDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private String jobTitle;

    // Experience specifications
    private Integer minExperienceYears;
    private Integer maxExperienceYears;
    private Boolean isFresherEligible;
    private String experienceLevel;

    // Skills
    @Builder.Default
    private List<String> mandatorySkills = new ArrayList<>();
    @Builder.Default
    private List<String> preferredSkills = new ArrayList<>();

    // Qualifications & Certifications
    private String minimumQualificationLevel; // E.g., BACHELORS, MASTERS, DIPLOMA
    @Builder.Default
    private List<String> structuredQualifications = new ArrayList<>();
    @Builder.Default
    private List<String> mandatoryCertifications = new ArrayList<>();
    @Builder.Default
    private List<String> preferredCertifications = new ArrayList<>();

    // Completeness posture of job requirements
    private Boolean isJobRequirementsComplete;
    @Builder.Default
    private List<String> missingJobRequirementFields = new ArrayList<>();
}

