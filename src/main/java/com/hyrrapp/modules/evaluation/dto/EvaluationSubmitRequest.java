package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationSubmitRequest {

    private Long scorecardId;
    private Integer scorecardVersion;

    private List<EvaluationCriterionResponseDto> criterionResponses;

    @NotNull(message = "Overall recommendation is required")
    private EvaluationRecommendation recommendation;

    private String feedback;
    private String strengths;
    private String weaknessesOrConcerns;
    private Boolean isConfidential;

    // Optional legacy score fields for backward compatibility
    private Integer technicalScore;
    private Integer communicationScore;
    private Integer problemSolvingScore;
    private Integer systemDesignScore;
}

