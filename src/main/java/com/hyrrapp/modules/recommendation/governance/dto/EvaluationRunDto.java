package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationEvaluationRunEntity;
import com.hyrrapp.modules.recommendation.governance.enums.EvaluationScope;
import com.hyrrapp.modules.recommendation.governance.enums.EvaluationStatus;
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
public class EvaluationRunDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String evaluationId;
    private EvaluationScope scope;
    private Long tenantId;
    private String metricDefinitionsVersion;
    private String recommendationRuleVersion;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;
    private long eligibleRecordsCount;
    private long evaluatedRecordsCount;
    private long excludedRecordsCount;
    private double feedbackCoverageRate;
    private double positiveFeedbackRate;
    private double dismissalRate;
    private double actionRate;
    private double staleRecommendationRate;
    private double explanationCompletenessRate;
    private double dataQualityFailureRate;
    private double duplicateRecommendationRate;
    private EvaluationStatus status;
    private String executionSummary;
    private String triggeredBy;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;

    public static EvaluationRunDto fromEntity(RecommendationEvaluationRunEntity entity) {
        if (entity == null) return null;
        return EvaluationRunDto.builder()
                .id(entity.getId())
                .evaluationId(entity.getEvaluationId())
                .scope(entity.getScope())
                .tenantId(entity.getTenantId())
                .metricDefinitionsVersion(entity.getMetricDefinitionsVersion())
                .recommendationRuleVersion(entity.getRecommendationRuleVersion())
                .windowStart(entity.getWindowStart())
                .windowEnd(entity.getWindowEnd())
                .eligibleRecordsCount(entity.getEligibleRecordsCount())
                .evaluatedRecordsCount(entity.getEvaluatedRecordsCount())
                .excludedRecordsCount(entity.getExcludedRecordsCount())
                .feedbackCoverageRate(entity.getFeedbackCoverageRate())
                .positiveFeedbackRate(entity.getPositiveFeedbackRate())
                .dismissalRate(entity.getDismissalRate())
                .actionRate(entity.getActionRate())
                .staleRecommendationRate(entity.getStaleRecommendationRate())
                .explanationCompletenessRate(entity.getExplanationCompletenessRate())
                .dataQualityFailureRate(entity.getDataQualityFailureRate())
                .duplicateRecommendationRate(entity.getDuplicateRecommendationRate())
                .status(entity.getStatus())
                .executionSummary(entity.getExecutionSummary())
                .triggeredBy(entity.getTriggeredBy())
                .createdAt(entity.getCreatedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }
}

