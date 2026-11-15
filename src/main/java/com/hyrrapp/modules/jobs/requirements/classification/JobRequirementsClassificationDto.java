package com.hyrrapp.modules.jobs.requirements.classification;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Standardized Job Requirements Classification Bundle for Module 22.
 * Delivers clean, structured segregation of Required vs Preferred skills,
 * qualifications, certifications, and experience bounds.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobRequirementsClassificationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;

    // Skills Segregation
    @Builder.Default
    private List<ClassifiedRequirementItemDto> requiredSkills = new ArrayList<>();
    @Builder.Default
    private List<ClassifiedRequirementItemDto> preferredSkills = new ArrayList<>();
    @Builder.Default
    private List<ClassifiedRequirementItemDto> informationalSkills = new ArrayList<>();

    // Experience
    private Integer minExperienceYears;
    private Integer maxExperienceYears;
    private Integer preferredExperienceYears;
    private Boolean isFresherEligible;
    private String experienceRangeFormatted;

    // Qualifications Segregation
    @Builder.Default
    private List<ClassifiedRequirementItemDto> requiredQualifications = new ArrayList<>();
    @Builder.Default
    private List<ClassifiedRequirementItemDto> preferredQualifications = new ArrayList<>();

    // Certifications Segregation
    @Builder.Default
    private List<ClassifiedRequirementItemDto> requiredCertifications = new ArrayList<>();
    @Builder.Default
    private List<ClassifiedRequirementItemDto> preferredCertifications = new ArrayList<>();

    // Completeness & Summary
    private Integer totalRequirementsCount;
    private Integer requiredCount;
    private Integer preferredCount;
    private Boolean hasUnspecifiedRequirements;
}

