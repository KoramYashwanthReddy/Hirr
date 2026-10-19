package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.ranking.*;

import java.util.List;

/**
 * Master service contract for Module 21: Unified Recommendation Ranking & Scoring Engine.
 * Provides unified, explainable, and deterministic ranking across all HirrApp recommendation families.
 */
public interface UnifiedRecommendationRankingService {

    /**
     * Evaluates, normalizes, contextualizes, and deterministically ranks a candidate pool,
     * applying pre-pagination bounded slicing.
     *
     * @param candidatePool Raw candidate recommendations eligible for ranking.
     * @param context       Contextual evaluation parameters (preferences, suppressions, weights).
     * @param page          Zero-based page index.
     * @param size          Page size.
     * @param <T>           Underlying payload type.
     * @return Paginated, ranked recommendations.
     */
    <T> PageResponse<RankedResult<T>> rank(List<RankableItem<T>> candidatePool, RankingContext context, int page, int size);

    /**
     * Ranks all candidate items without pagination.
     */
    <T> List<RankedResult<T>> rankAll(List<RankableItem<T>> candidatePool, RankingContext context);

    /**
     * Resolves the effective ranking configuration for a tenant or global defaults.
     */
    RankingConfigDto getRankingConfig(Long companyId);

    /**
     * Updates tenant-specific or global ranking parameters.
     */
    RankingConfigDto updateRankingConfig(UserPrincipal principal, Long companyId, RankingConfigDto newConfig);

    /**
     * Lists all registered ranking strategies and their supported families/semantics.
     */
    List<RankingStrategyInfoDto> getAvailableStrategies();

    /**
     * Evicts cached ranking configurations and results for a company.
     */
    void invalidateRankingCache(Long companyId);
}
