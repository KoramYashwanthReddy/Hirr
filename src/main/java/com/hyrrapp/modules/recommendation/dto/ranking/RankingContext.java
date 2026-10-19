package com.hyrrapp.modules.recommendation.dto.ranking;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import lombok.*;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Contextual parameters provided to ranking strategies during candidate evaluation.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankingContext {

    /**
     * Authenticated caller principal.
     */
    private UserPrincipal principal;

    /**
     * Company context (for multi-tenant isolation).
     */
    private Long companyId;

    /**
     * Stored user preferences (Module 06).
     */
    private UserRecommendationPreference userPreferences;

    /**
     * Set of dismissed or suppressed entity IDs (Module 10).
     */
    @Builder.Default
    private Set<Long> suppressedTargetIds = new HashSet<>();

    /**
     * Optional requested sort order ("SCORE", "DATE", "PRIORITY", "EXPERIENCE").
     */
    @Builder.Default
    private String sortBy = "SCORE";

    /**
     * Optional requested sort direction ("ASC", "DESC").
     */
    @Builder.Default
    private String sortDirection = "DESC";

    /**
     * Weight given to temporal freshness (0.0 to 1.0, default 0.15).
     */
    @Builder.Default
    private Double freshnessWeight = 0.15;

    /**
     * Weight given to user preference alignment (0.0 to 1.0, default 0.20).
     */
    @Builder.Default
    private Double preferenceWeight = 0.20;

    /**
     * Minimum score threshold to qualify for ranked results.
     */
    @Builder.Default
    private Double minScoreThreshold = 0.0;

    /**
     * Allow ranking multiple families together in composite view.
     */
    @Builder.Default
    private Boolean allowCrossFamily = false;

    /**
     * Maximum candidates to evaluate before pagination.
     */
    @Builder.Default
    private Integer candidatePoolLimit = 200;

    /**
     * Optional Module 25 experiment context.
     */
    private Long experimentId;
    private Long variantId;
    private String variantKey;
    private String rankingStrategyOverride;

    public boolean isSuppressed(Long targetId) {
        if (targetId == null || suppressedTargetIds == null) {
            return false;
        }
        return suppressedTargetIds.contains(targetId);
    }
}
