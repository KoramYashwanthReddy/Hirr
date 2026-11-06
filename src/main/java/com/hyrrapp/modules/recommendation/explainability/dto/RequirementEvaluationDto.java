package com.hyrrapp.modules.recommendation.explainability.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory;
import com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Detailed requirement evaluation for explainable match scoring (Module 18).
 * Connects an explicit job requirement to candidate verified evidence, provenance, and evaluation status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RequirementEvaluationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String requirementId;
    private RequirementCategory category;
    private String canonicalName;
    private String originalLabel;
    private RequirementEvaluationStatus status;
    private Double applicableWeight;
    private Double earnedContribution;
    private String candidateEvidence;
    private String evidenceSource;
    private String confidenceLevel;
    private String rationale;
}

