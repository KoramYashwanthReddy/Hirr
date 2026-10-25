package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.CandidateEvaluation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateEvaluationResponse {

    private Long id;
    private Long applicationId;
    private Long reviewerId;
    private String reviewerName;
    private String reviewerEmail;
    private String stage;
    private Integer rating;
    private String recommendation;
    private String summaryNotes;
    private Integer technicalScore;
    private Integer culturalScore;
    private String strengths;
    private String weaknesses;
    private Boolean isConfidential;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static CandidateEvaluationResponse fromEntity(CandidateEvaluation evaluation) {
        if (evaluation == null) return null;
        return CandidateEvaluationResponse.builder()
                .id(evaluation.getId())
                .applicationId(evaluation.getApplication() != null ? evaluation.getApplication().getId() : null)
                .reviewerId(evaluation.getReviewer() != null ? evaluation.getReviewer().getId() : null)
                .reviewerName(evaluation.getReviewerName() != null ? evaluation.getReviewerName() :
                        (evaluation.getReviewer() != null ? evaluation.getReviewer().getName() : null))
                .reviewerEmail(evaluation.getReviewerEmail() != null ? evaluation.getReviewerEmail() :
                        (evaluation.getReviewer() != null ? evaluation.getReviewer().getEmail() : null))
                .stage(evaluation.getStage())
                .rating(evaluation.getRating())
                .recommendation(evaluation.getRecommendation())
                .summaryNotes(evaluation.getSummaryNotes())
                .technicalScore(evaluation.getTechnicalScore())
                .culturalScore(evaluation.getCulturalScore())
                .strengths(evaluation.getStrengths())
                .weaknesses(evaluation.getWeaknesses())
                .isConfidential(evaluation.getIsConfidential())
                .createdAt(evaluation.getCreatedAt())
                .updatedAt(evaluation.getUpdatedAt())
                .build();
    }
}
