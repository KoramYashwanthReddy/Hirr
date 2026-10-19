package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.ranking.*;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.UnifiedRecommendationRankingService;
import com.hyrrapp.modules.recommendation.service.ranking.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 21: Unified Recommendation Ranking & Scoring Engine.
 * Provides unified, explainable, and deterministic ranking across all HirrApp recommendation families.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UnifiedRecommendationRankingServiceImpl implements UnifiedRecommendationRankingService {

    private final List<RecommendationRankingStrategy> strategies;
    private final UnifiedCrossFamilyRankingStrategy crossFamilyStrategy;
    private final RecommendationConfigProperties configProperties;
    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final UserRecommendationPreferenceRepository preferenceRepository;
    private final RedisKeyService redisKeyService;
    private final CacheService cacheService;
    private final CacheInvalidationService cacheInvalidationService;

    private static final long CONFIG_CACHE_TTL = 1800; // 30 minutes

    @Override
    public <T> PageResponse<RankedResult<T>> rank(List<RankableItem<T>> candidatePool, RankingContext context, int page, int size) {
        List<RankedResult<T>> allRanked = rankAll(candidatePool, context);

        int pageSize = Math.min(Math.max(1, size), 100);
        int pageIndex = Math.max(0, page);
        int totalElements = allRanked.size();

        int start = Math.min(pageIndex * pageSize, totalElements);
        int end = Math.min(start + pageSize, totalElements);

        List<RankedResult<T>> pageContent = allRanked.subList(start, end);
        PageImpl<RankedResult<T>> pageResult = new PageImpl<>(pageContent, PageRequest.of(pageIndex, pageSize), totalElements);

        return PageResponse.of(pageResult);
    }

    @Override
    public <T> List<RankedResult<T>> rankAll(List<RankableItem<T>> candidatePool, RankingContext context) {
        if (candidatePool == null || candidatePool.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. Check feature flag
        if (!configProperties.isRankingEnabled()) {
            log.info("Unified ranking engine is disabled by configuration. Applying baseline raw score sort.");
            return fallbackBaselineSort(candidatePool);
        }

        // 2. Bound candidate pool
        int poolLimit = context != null && context.getCandidatePoolLimit() != null
                ? context.getCandidatePoolLimit()
                : configProperties.getRankingCandidatePoolLimit();
        List<RankableItem<T>> boundedPool = candidatePool.stream()
                .limit(poolLimit)
                .collect(Collectors.toList());

        // 3. Filter suppressed / dismissed recommendations
        List<RankableItem<T>> eligibleItems = boundedPool.stream()
                .filter(item -> {
                    if (context != null && item.getTargetId() != null && context.isSuppressed(item.getTargetId())) {
                        return false;
                    }
                    return true;
                })
                .collect(Collectors.toList());

        if (eligibleItems.isEmpty()) {
            return Collections.emptyList();
        }

        // 4. Resolve Ranking Strategy
        RecommendationRankingStrategy strategy = resolveStrategy(eligibleItems, context);

        // 5. Execute Strategy Ranking
        List<RankedResult<T>> ranked = strategy.rank(eligibleItems, context);

        // 6. Minimum Score Threshold Filtering
        double minScore = context != null && context.getMinScoreThreshold() != null
                ? context.getMinScoreThreshold()
                : configProperties.getRankingMinScoreThreshold();

        if (minScore > 0.0) {
            ranked = ranked.stream()
                    .filter(r -> r.getFinalRankScore() >= minScore)
                    .collect(Collectors.toList());

            // Re-assign ranks after threshold filtering
            for (int i = 0; i < ranked.size(); i++) {
                ranked.get(i).setRank(i + 1);
            }
        }

        if (context != null && context.getExperimentId() != null) {
            for (RankedResult<T> item : ranked) {
                item.setExperimentId(context.getExperimentId());
                item.setVariantId(context.getVariantId());
                item.setVariantKey(context.getVariantKey());
            }
        }

        return ranked;
    }

    @Override
    public RankingConfigDto getRankingConfig(Long companyId) {
        String cacheKey = redisKeyService.getRankingConfigKey(companyId);
        Optional<RankingConfigDto> cached = cacheService.get(cacheKey, RankingConfigDto.class);
        if (cached != null && cached.isPresent()) {
            return cached.get();
        }

        RankingConfigDto config = RankingConfigDto.builder()
                .rankingEnabled(configProperties.isRankingEnabled())
                .defaultStrategy(configProperties.getRankingStrategy())
                .freshnessWeight(configProperties.getRankingFreshnessWeight())
                .preferenceWeight(configProperties.getRankingPreferenceWeight())
                .minScoreThreshold(configProperties.getRankingMinScoreThreshold())
                .candidatePoolLimit(configProperties.getRankingCandidatePoolLimit())
                .cacheTtlMinutes(configProperties.getCacheTtlMinutes())
                .version("v21.1.0")
                .build();

        cacheService.set(cacheKey, config, CONFIG_CACHE_TTL);
        return config;
    }

    @Override
    public RankingConfigDto updateRankingConfig(UserPrincipal principal, Long companyId, RankingConfigDto newConfig) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to manage ranking configuration");
        }
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        } else {
            if (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN) {
                throw new AccessDeniedException("Only platform administrators (ADMIN / SUPER_ADMIN) can configure global recommendation ranking");
            }
        }

        if (newConfig == null) {
            throw new IllegalArgumentException("Ranking configuration request cannot be null");
        }

        // Apply validated runtime changes
        configProperties.setRankingEnabled(newConfig.isRankingEnabled());
        if (newConfig.getDefaultStrategy() != null && !newConfig.getDefaultStrategy().isBlank()) {
            configProperties.setRankingStrategy(newConfig.getDefaultStrategy());
        }
        if (newConfig.getFreshnessWeight() >= 0.0 && newConfig.getFreshnessWeight() <= 1.0) {
            configProperties.setRankingFreshnessWeight(newConfig.getFreshnessWeight());
        }
        if (newConfig.getPreferenceWeight() >= 0.0 && newConfig.getPreferenceWeight() <= 1.0) {
            configProperties.setRankingPreferenceWeight(newConfig.getPreferenceWeight());
        }
        if (newConfig.getMinScoreThreshold() >= 0.0 && newConfig.getMinScoreThreshold() <= 100.0) {
            configProperties.setRankingMinScoreThreshold(newConfig.getMinScoreThreshold());
        }
        if (newConfig.getCandidatePoolLimit() >= 10 && newConfig.getCandidatePoolLimit() <= 500) {
            configProperties.setRankingCandidatePoolLimit(newConfig.getCandidatePoolLimit());
        }

        // Invalidate Redis cache
        invalidateRankingCache(companyId);
        log.info("Ranking configuration updated by principal #{} for company #{}", principal.getId(), companyId);

        return getRankingConfig(companyId);
    }

    @Override
    public List<RankingStrategyInfoDto> getAvailableStrategies() {
        return strategies.stream()
                .map(s -> {
                    RankingStrategyType type = s.getStrategyType();
                    List<RankingFamily> families = Arrays.stream(RankingFamily.values())
                            .filter(f -> s.supports(f, null))
                            .toList();
                    List<ScoreSemantics> semantics = Arrays.stream(ScoreSemantics.values())
                            .filter(sem -> s.supports(null, sem))
                            .toList();
                    return RankingStrategyInfoDto.builder()
                            .strategyType(type)
                            .name(type.getDisplayName())
                            .description(type.getDescription())
                            .supportedFamilies(families)
                            .supportedSemantics(semantics)
                            .active(true)
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    public void invalidateRankingCache(Long companyId) {
        cacheInvalidationService.invalidateRankingCache(companyId);
    }

    private <T> RecommendationRankingStrategy resolveStrategy(List<RankableItem<T>> items, RankingContext context) {
        // Explicit strategy requested in context
        if (context != null && context.getAllowCrossFamily() != null && context.getAllowCrossFamily()) {
            return crossFamilyStrategy;
        }

        Set<RankingFamily> distinctFamilies = items.stream()
                .map(RankableItem::resolveRankingFamily)
                .collect(Collectors.toSet());

        // Multi-family composite feed
        if (distinctFamilies.size() > 1) {
            log.debug("Multi-family recommendation set detected ({}). Delegating to UnifiedCrossFamilyRankingStrategy.", distinctFamilies);
            return crossFamilyStrategy;
        }

        RankingFamily family = distinctFamilies.iterator().next();
        ScoreSemantics semantics = items.get(0).getScoreSemantics();

        return strategies.stream()
                .filter(s -> !(s instanceof UnifiedCrossFamilyRankingStrategy))
                .filter(s -> s.supports(family, semantics))
                .findFirst()
                .orElse(crossFamilyStrategy);
    }

    private <T> List<RankedResult<T>> fallbackBaselineSort(List<RankableItem<T>> candidatePool) {
        List<RankedResult<T>> list = new ArrayList<>();
        for (RankableItem<T> item : candidatePool) {
            double raw = item.getRawScore() != null ? item.getRawScore() : 50.0;
            double norm = Math.min(100.0, Math.max(0.0, raw));
            list.add(RankedResult.<T>builder()
                    .id(item.getId())
                    .targetId(item.getTargetId())
                    .category(item.getCategory())
                    .rankingFamily(item.resolveRankingFamily())
                    .scoreSemantics(item.getScoreSemantics())
                    .rawScore(raw)
                    .normalizedScore(norm)
                    .finalRankScore(norm)
                    .priority(item.getPriority())
                    .rankingExplanation("Ranked via baseline raw score fallback")
                    .scoreBreakdown(Map.of("raw_score", raw, "normalized_score", norm))
                    .matchHighlights(item.getMatchHighlights())
                    .payload(item.getPayload())
                    .build());
        }

        list.sort((a, b) -> {
            int cmp = Double.compare(b.getFinalRankScore(), a.getFinalRankScore());
            if (cmp != 0) return cmp;
            return a.getId().compareTo(b.getId());
        });

        for (int i = 0; i < list.size(); i++) {
            list.get(i).setRank(i + 1);
        }
        return list;
    }

    private void assertAdminOrCompanyOwner(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        Role r = principal.getRole();
        if (r != Role.ADMIN && r != Role.SUPER_ADMIN && r != Role.COMPANY_OWNER && r != Role.COMPANY_ADMIN) {
            throw new AccessDeniedException("Access denied: Administrative privileges required to update ranking configuration");
        }
    }
}
