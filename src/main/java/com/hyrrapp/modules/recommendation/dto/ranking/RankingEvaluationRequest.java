package com.hyrrapp.modules.recommendation.dto.ranking;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Request payload for POST /api/v1/recommendations/ranking/evaluate.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankingEvaluationRequest {

    /**
     * Target ranking family (optional, inferred from items if omitted).
     */
    private RankingFamily rankingFamily;

    /**
     * Specific ranking strategy to force (optional, auto-resolved if omitted).
     */
    private RankingStrategyType preferredStrategy;

    /**
     * Requested sort field.
     */
    @Builder.Default
    private String sortBy = "SCORE";

    /**
     * Requested sort direction.
     */
    @Builder.Default
    private String sortDirection = "DESC";

    /**
     * Bounded pagination page (0-based).
     */
    @Min(0)
    @Builder.Default
    private Integer page = 0;

    /**
     * Bounded pagination size.
     */
    @Min(1)
    @Max(100)
    @Builder.Default
    private Integer size = 20;

    /**
     * Candidates to evaluate and rank.
     */
    @NotEmpty(message = "Candidate items list cannot be empty")
    @Builder.Default
    private List<RankableItem<Object>> items = new ArrayList<>();
}
