package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.alignment.enums.AlignmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 22: Experience tenure and duration alignment against job posting requirements.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExperienceAlignmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer minRequiredYears;
    private Integer maxRequiredYears;
    private String requiredLevel; // e.g. "Senior", "Mid-Level"

    private Double candidateTotalYears;
    private Double candidateRelevantYears;
    private Integer recordedRolesCount;

    private AlignmentStatus status;
    private String evidenceSource;
    private String rationale;
}

