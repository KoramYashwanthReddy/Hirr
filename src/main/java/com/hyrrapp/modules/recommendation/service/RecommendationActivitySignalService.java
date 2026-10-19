package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationSignalSummaryDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Service contract providing validated behavioral signals extracted from user interactions and impressions.
 * Consumed by Module 08 (Interest Profiling) and downstream recommendation ranking strategies.
 */
public interface RecommendationActivitySignalService {

    /**
     * Retrieves distinct target IDs matching specific activity types within a time window.
     */
    List<Long> getInteractedTargetIds(Long userId, RecommendationCategory category, Collection<RecommendationActivityType> types, LocalDateTime since);

    /**
     * Retrieves target IDs associated with positive affinity signals (views, clicks, saves, applies, follows).
     */
    List<Long> getPositiveSignalTargetIds(Long userId, RecommendationCategory category, LocalDateTime since);

    /**
     * Retrieves target IDs associated with negative signals (dismissals, unsaves, unfollows).
     */
    List<Long> getNegativeSignalTargetIds(Long userId, RecommendationCategory category, LocalDateTime since);

    /**
     * Aggregates total interaction volume grouped by category.
     */
    Map<String, Long> getCategoryInteractionCounts(Long userId, LocalDateTime since);

    /**
     * Synthesizes a comprehensive signal profile for the authenticated user.
     */
    RecommendationSignalSummaryDto getSignalSummary(UserPrincipal principal);
}
