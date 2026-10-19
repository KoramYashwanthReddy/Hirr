package com.hyrrapp.modules.recommendation.service.ranking;

import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;

import java.util.List;

/**
 * Pluggable strategy contract for ranking recommendation items within a specific domain family.
 */
public interface RecommendationRankingStrategy {

    /**
     * Determines whether this strategy can evaluate and rank items of the specified family and semantics.
     */
    boolean supports(RankingFamily family, ScoreSemantics semantics);

    /**
     * Returns the formal identifier of this strategy.
     */
    RankingStrategyType getStrategyType();

    /**
     * Executes ranking on the eligible candidate items, applying normalization,
     * contextual boosts, deterministic tie-breaking, and explanation generation.
     *
     * @param items   Candidate items that have already passed basic eligibility checks.
     * @param context Contextual parameters including user preferences, weights, and constraints.
     * @param <T>     Underlying payload type.
     * @return Deterministically ordered and ranked results.
     */
    <T> List<RankedResult<T>> rank(List<RankableItem<T>> items, RankingContext context);
}
