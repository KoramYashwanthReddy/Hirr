package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationGovernanceFindingEntity;
import com.hyrrapp.modules.recommendation.governance.enums.FindingReviewStatus;
import com.hyrrapp.modules.recommendation.governance.enums.FindingSeverity;
import com.hyrrapp.modules.recommendation.governance.enums.GovernanceFindingType;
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
public class GovernanceFindingDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String findingId;
    private String evaluationRunId;
    private Long companyId;
    private GovernanceFindingType findingType;
    private FindingSeverity severity;
    private FindingReviewStatus reviewStatus;
    private String title;
    private String description;
    private String impactAssessment;
    private String recommendedRemediation;
    private String reviewedBy;
    private String reviewNotes;
    private LocalDateTime reviewedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static GovernanceFindingDto fromEntity(RecommendationGovernanceFindingEntity entity) {
        if (entity == null) return null;
        return GovernanceFindingDto.builder()
                .id(entity.getId())
                .findingId(entity.getFindingId())
                .evaluationRunId(entity.getEvaluationRunId())
                .companyId(entity.getCompanyId())
                .findingType(entity.getFindingType())
                .severity(entity.getSeverity())
                .reviewStatus(entity.getReviewStatus())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .impactAssessment(entity.getImpactAssessment())
                .recommendedRemediation(entity.getRecommendedRemediation())
                .reviewedBy(entity.getReviewedBy())
                .reviewNotes(entity.getReviewNotes())
                .reviewedAt(entity.getReviewedAt())
                .resolvedAt(entity.getResolvedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

