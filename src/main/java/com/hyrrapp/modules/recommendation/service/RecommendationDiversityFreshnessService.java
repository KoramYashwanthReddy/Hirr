package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.diversity.DiversityConfigDto;
import com.hyrrapp.modules.recommendation.dto.diversity.DiversityFilterResponse;
import com.hyrrapp.modules.recommendation.dto.diversity.SuppressedItemDto;
import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;

import java.util.List;

/**
 * Service contract for Module 22: Recommendation Diversity, Freshness & Duplicate Suppression Engine.
 * Integrates canonical deduplication, stale entity exclusion, impression fatigue mitigation,
 * temporal freshness decay, and preference-preserving attribute diversity.
 */
public interface RecommendationDiversityFreshnessService {

    /**
     * Complete diversity, freshness, deduplication, and ranking pipeline for candidate items.
     *
     * @param candidates     Initial raw candidate items.
     * @param context        Ranking and user contextual parameters.
     * @param overrideConfig Optional runtime configuration overrides.
     * @param page           Zero-based page index.
     * @param size           Page size.
     * @param <T>            Payload type.
     * @return Paginated result with telemetry metrics and audit records of suppressed items.
     */
    <T> DiversityFilterResponse<T> filterAndRank(
            List<RankableItem<T>> candidates,
            RankingContext context,
            DiversityConfigDto overrideConfig,
            int page,
            int size
    );

    /**
     * Performs exact canonical and near-duplicate cluster suppression on a candidate pool.
     */
    <T> List<RankableItem<T>> suppressDuplicates(
            List<RankableItem<T>> candidates,
            DiversityConfigDto config,
            List<SuppressedItemDto> suppressionAudit
    );

    /**
     * Excludes stale, closed, expired, or completed items using source lifecycle state.
     */
    <T> List<RankableItem<T>> excludeStaleOrClosed(
            List<RankableItem<T>> candidates,
            List<SuppressedItemDto> suppressionAudit
    );

    /**
     * Applies impression fatigue penalties and cooldowns using actual view tracking.
     */
    <T> List<RankableItem<T>> applyImpressionFatigue(
            Long userId,
            RecommendationCategory category,
            List<RankableItem<T>> candidates,
            DiversityConfigDto config,
            List<SuppressedItemDto> suppressionAudit
    );

    /**
     * Diversifies recommendations across company and category attributes while strictly
     * honoring explicit user preferences and exempting urgent workflow tasks.
     */
    <T> List<RankableItem<T>> applyDiversitySelection(
            List<RankableItem<T>> candidates,
            RankingContext context,
            DiversityConfigDto config,
            List<SuppressedItemDto> suppressionAudit
    );

    /**
     * Resolves effective diversity and freshness configuration for a tenant or global defaults.
     */
    DiversityConfigDto getDiversityConfig(Long companyId);

    /**
     * Updates tenant-specific or global diversity configuration.
     */
    DiversityConfigDto updateDiversityConfig(UserPrincipal principal, Long companyId, DiversityConfigDto newConfig);

    /**
     * Evicts cached diversity configs and results.
     */
    void invalidateDiversityCache(Long companyId);
}
