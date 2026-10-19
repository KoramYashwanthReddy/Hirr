package com.hyrrapp.modules.recommendation.explainability.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Request payload for detailed match reason queries and explanation evaluation.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MatchReasonRequest {

    private String recommendationId;

    @NotNull(message = "Target entity ID is required")
    private Long targetId;

    @NotNull(message = "Recommendation category is required")
    private RecommendationCategory category;

    /** Optional Job ID when explaining candidate-to-job match */
    private Long jobId;

    /** Optional Candidate ID when explaining candidate-to-job match */
    private Long candidateId;

    /** Optional contextual signals or overrides */
    @Builder.Default
    private Map<String, Object> contextualSignals = new HashMap<>();
}
