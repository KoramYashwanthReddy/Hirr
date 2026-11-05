package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Requisition criteria container for candidate eligibility matching (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobEligibilityRequirementDto {
    private Long jobId;
    private String jobTitle;
    private Long companyId;

    // Experience Requirements
    private Double minTotalExperienceYears;
    private Double maxTotalExperienceYears;
    private String relevantExperienceDomain;
    private Double minRelevantExperienceYears;

    // Educational Requirements
    @Builder.Default
    private QualificationLevel requiredQualificationLevel = QualificationLevel.NONE;
    private String requiredDegree;
    private String requiredFieldOfStudy;
    @Builder.Default
    private Boolean allowEquivalentQualifications = true;

    // Certifications
    @Builder.Default
    private List<CertificationRequirementInputDto> requiredCertifications = new ArrayList<>();

    // Employment Type & Location
    @Builder.Default
    private List<String> permittedEmploymentTypes = new ArrayList<>();
    @Builder.Default
    private List<String> permittedWorkModes = new ArrayList<>();
    @Builder.Default
    private List<String> permittedLocations = new ArrayList<>();

    // Mandatory flags
    @Builder.Default
    private Boolean requireWorkAuthorization = false;
    @Builder.Default
    private List<String> mandatoryCriteriaKeys = new ArrayList<>();
}

