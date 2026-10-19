package com.hyrrapp.modules.recommendation.dto.ranking;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import lombok.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Output of the unified ranking engine representing an ordered, scored, and explained recommendation.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankedResult<T> {

    /**
     * Unique stable recommendation identifier.
     */
    private String id;

    /**
     * Database target entity ID.
     */
    private Long targetId;

    /**
     * Final 1-based ordinal rank within the evaluated candidate pool.
     */
    private int rank;

    /**
     * Categorical classification.
     */
    private RecommendationCategory category;

    /**
     * Family governing the ranking logic applied.
     */
    private RankingFamily rankingFamily;

    /**
     * Explicit semantics of the score.
     */
    private ScoreSemantics scoreSemantics;

    /**
     * Original raw score from the source recommendation engine.
     */
    private Double rawScore;

    /**
     * Normalized score strictly calibrated into [0.0, 100.0].
     */
    private Double normalizedScore;

    /**
     * Final calibrated ranking score incorporating preferences, freshness, and context.
     */
    private Double finalRankScore;

    /**
     * Business priority, if applicable.
     */
    private HiringActionPriority priority;

    /**
     * Clear, human-readable explanation explaining why this recommendation is ranked at its position.
     */
    private String rankingExplanation;

    /**
     * Granular breakdown of positive and negative adjustments contributing to the final score.
     */
    @Builder.Default
    private Map<String, Double> scoreBreakdown = new LinkedHashMap<>();

    /**
     * Key matching attribute tags or highlights.
     */
    @Builder.Default
    private List<String> matchHighlights = new ArrayList<>();

    /**
     * Optional Module 25 experiment attribution context.
     */
    private Long experimentId;
    private Long variantId;
    private String variantKey;

    /**
     * Preserved domain payload.
     */
    private T payload;
}
