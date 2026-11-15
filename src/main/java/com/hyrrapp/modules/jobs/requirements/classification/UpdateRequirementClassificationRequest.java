package com.hyrrapp.modules.jobs.requirements.classification;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Standardized update payload for job requirement classifications.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UpdateRequirementClassificationRequest {

    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> preferredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> requiredQualifications = new ArrayList<>();

    @Builder.Default
    private List<String> preferredQualifications = new ArrayList<>();

    @Builder.Default
    private List<String> requiredCertifications = new ArrayList<>();

    @Builder.Default
    private List<String> preferredCertifications = new ArrayList<>();

    private Integer minExperienceYears;
    private Integer maxExperienceYears;
    private Integer preferredExperienceYears;
    private Boolean isFresherEligible;
}

