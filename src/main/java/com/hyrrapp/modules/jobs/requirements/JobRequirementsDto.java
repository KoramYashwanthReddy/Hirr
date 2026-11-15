package com.hyrrapp.modules.jobs.requirements;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Standardized Canonical Job Requirements and Completeness Model for Module 18.
 * Provides transparent representation of benefits, experience requirements,
 * fresher eligibility, qualifications, certifications, skills, and completeness status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobRequirementsDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;

    // Experience specifications
    private Integer minExperienceYears;
    private Integer maxExperienceYears;
    private String experienceLevel;
    private String experienceRangeFormatted;
    private Boolean isFresherEligible;

    // Skills
    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();
    @Builder.Default
    private List<String> preferredSkills = new ArrayList<>();

    // Qualifications & Certifications
    @Builder.Default
    private List<JobQualificationItemDto> structuredQualifications = new ArrayList<>();
    private String rawEducationRequirement;

    @Builder.Default
    private List<JobCertificationItemDto> structuredCertifications = new ArrayList<>();
    private String rawCertificationsRequirement;

    // Benefits
    @Builder.Default
    private List<JobBenefitItemDto> structuredBenefits = new ArrayList<>();
    @Builder.Default
    private List<String> benefitsList = new ArrayList<>();
    private String rawBenefits;

    // Completeness evaluation
    private RequirementCompletenessStatus completenessStatus;
    private Integer completenessScore; // 0 - 100
    @Builder.Default
    private List<String> missingElements = new ArrayList<>();
    private String completenessSummary;

    private String policyVersion;
}

