package com.hyrrapp.modules.recommendation.explainability.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.explainability.dto.MatchReasonDetailDto;
import com.hyrrapp.modules.recommendation.explainability.dto.RecommendationExplanationDto;
import com.hyrrapp.modules.recommendation.explainability.model.ExplanationFactorCategory;

import java.util.List;
import java.util.Map;

/**
 * Service contract for Module 23: Recommendation Explainability & Match Reason Engine.
 * Delivers evidence-grounded, transparent explanations answering "Why am I seeing this recommendation?"
 */
public interface RecommendationExplainabilityService {

    /**
     * Generates a structured, evidence-based explanation for any recommendation entity.
     *
     * @param principal authenticated caller
     * @param category recommendation category
     * @param targetId target database entity ID
     * @param contextualSignals contextual metadata or signals from ranking/diversity pipelines
     * @return structured explanation DTO
     */
    RecommendationExplanationDto explainRecommendation(
            UserPrincipal principal,
            RecommendationCategory category,
            Long targetId,
            Map<String, Object> contextualSignals
    );

    /**
     * Generates a deep-dive match reason evaluation for a candidate-job pairing.
     *
     * @param principal authenticated candidate or authorized recruiter
     * @param jobId target job requisition ID
     * @param candidateId candidate user ID (or null for self-evaluation)
     * @return match reason detail DTO
     */
    MatchReasonDetailDto explainCandidateJobMatch(
            UserPrincipal principal,
            Long jobId,
            Long candidateId
    );

    /**
     * Batch evaluates and generates explanations for candidate ranking items.
     */
    <T> List<RecommendationExplanationDto> batchExplain(
            UserPrincipal principal,
            List<RankableItem<T>> items,
            RankingContext context
    );

    /**
     * Returns all supported factor categories.
     */
    List<ExplanationFactorCategory> getSupportedFactorCategories();

    /**
     * Invalidates cached explanation for an entity.
     */
    void invalidateExplanationCache(Long targetId, RecommendationCategory category);
}
