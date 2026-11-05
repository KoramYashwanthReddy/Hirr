package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationFairnessAssessmentEntity;
import com.hyrrapp.modules.recommendation.governance.enums.OperationalGroupDimension;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FairnessAssessmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String assessmentId;
    private String evaluationRunId;
    private Long companyId;
    private String methodologyVersion;
    private OperationalGroupDimension operationalGroupDimension;
    private String operationalGroupValue;
    private long eligibleCount;
    private long evaluatedCount;
    private double actionRate;
    private double dismissalRate;
    private double staleRate;
    private double explanationCompletenessRate;
    private double disparityIndex;
    private String findingsSummary;
    private LocalDateTime createdAt;

    public static FairnessAssessmentDto fromEntity(RecommendationFairnessAssessmentEntity entity) {
        if (entity == null) return null;
        return FairnessAssessmentDto.builder()
                .id(entity.getId())
                .assessmentId(entity.getAssessmentId())
                .evaluationRunId(entity.getEvaluationRunId())
                .companyId(entity.getCompanyId())
                .methodologyVersion(entity.getMethodologyVersion())
                .operationalGroupDimension(entity.getOperationalGroupDimension())
                .operationalGroupValue(entity.getOperationalGroupValue())
                .eligibleCount(entity.getEligibleCount())
                .evaluatedCount(entity.getEvaluatedCount())
                .actionRate(entity.getActionRate())
                .dismissalRate(entity.getDismissalRate())
                .staleRate(entity.getStaleRate())
                .explanationCompletenessRate(entity.getExplanationCompletenessRate())
                .disparityIndex(entity.getDisparityIndex())
                .findingsSummary(entity.getFindingsSummary())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

