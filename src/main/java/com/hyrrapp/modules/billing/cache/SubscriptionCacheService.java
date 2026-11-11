package com.hyrrapp.modules.billing.cache;

import com.hyrrapp.modules.billing.dto.PlanDefinitionDto;

import java.util.List;
import java.util.Optional;

/**
 * Authoritative Redis Cache, Invalidation & Subscription Consistency Service.
 * Implements strict cache-aside, multi-instance generation tracking, and deterministic stale-write race prevention.
 */
public interface SubscriptionCacheService {

    long getGeneration(CacheCategory category);

    long bumpGeneration(CacheCategory category, String reason, String actor);

    Optional<List<PlanDefinitionDto>> getPublishedCatalog(String audience);

    void putPublishedCatalog(String audience, List<PlanDefinitionDto> catalog, long generationToken);

    void invalidateCatalog(String reason, String actor);

    Optional<CachedPriceDto> getPlanPrice(Long planVersionId, String currency);

    void putPlanPrice(Long planVersionId, String currency, CachedPriceDto price, long generationToken);

    void invalidatePlanPrice(Long planVersionId, String currency, String reason, String actor);

    Optional<CachedSubscriptionSummaryDto> getSubscriptionSummary(Long subscriptionId, Long accountId);

    void putSubscriptionSummary(Long subscriptionId, Long accountId, CachedSubscriptionSummaryDto summary, long generationToken);

    void invalidateSubscription(Long subscriptionId, Long accountId, String reason, String actor);

    Optional<Boolean> getEntitlement(Long accountId, String featureKey);

    void putEntitlement(Long accountId, String featureKey, Boolean allowed, long generationToken);

    void invalidateEntitlements(Long accountId, String reason, String actor);

    int retryFailedInvalidations(int maxRetries, int batchSize);

    void invalidateCategory(CacheCategory category, String reason, String actor);

    CacheMetricsDto getMetrics();

    List<CachePolicy> getPolicies();

    boolean isRedisAvailable();

    void resetMetrics();
}
