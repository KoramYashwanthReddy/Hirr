package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.EvaluationRecommendation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewEvaluationRequest {

    @NotNull(message = "Technical score is required")
    @Min(value = 1, message = "Technical score must be between 1 and 5")
    @Max(value = 5, message = "Technical score must be between 1 and 5")
    private Integer technicalScore;

    @NotNull(message = "Communication score is required")
    @Min(value = 1, message = "Communication score must be between 1 and 5")
    @Max(value = 5, message = "Communication score must be between 1 and 5")
    private Integer communicationScore;

    @NotNull(message = "Problem solving score is required")
    @Min(value = 1, message = "Problem solving score must be between 1 and 5")
    @Max(value = 5, message = "Problem solving score must be between 1 and 5")
    private Integer problemSolvingScore;

    @Min(value = 1, message = "System design score must be between 1 and 5")
    @Max(value = 5, message = "System design score must be between 1 and 5")
    private Integer systemDesignScore;

    @NotNull(message = "Recommendation is required")
    private EvaluationRecommendation recommendation;

    private String feedback;

    private String strengths;

    private String areasOfImprovement;

    @com.fasterxml.jackson.annotation.JsonProperty("isDraft")
    @Builder.Default
    private Boolean isDraft = false;

    public boolean isDraft() {
        return Boolean.TRUE.equals(isDraft);
    }
}
