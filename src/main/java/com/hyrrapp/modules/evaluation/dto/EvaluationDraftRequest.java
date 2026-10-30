package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationDraftRequest {
    private Long scorecardId;
    private Integer scorecardVersion;
    private List<EvaluationCriterionResponseDto> criterionResponses;
    private EvaluationRecommendation recommendation;
    private String feedback;
    private String strengths;
    private String weaknessesOrConcerns;
    private Integer technicalScore;
    private Integer communicationScore;
    private Integer problemSolvingScore;
    private Integer systemDesignScore;
}

