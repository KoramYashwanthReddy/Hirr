package com.hyrrapp.modules.jobs.requirements.classification;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Standardized classified item representing a job-specific skill, qualification, or certification requirement.
 * Associates a canonical identifier with a job-specific requirement classification.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ClassifiedRequirementItemDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long canonicalId;
    private String name;
    private String canonicalName;
    private RequirementClassification classification;
    private String category;
    private String level; // For qualifications: e.g., BACHELORS, MASTERS
    private Integer minExperienceYears; // For experience: minimum required years
}

