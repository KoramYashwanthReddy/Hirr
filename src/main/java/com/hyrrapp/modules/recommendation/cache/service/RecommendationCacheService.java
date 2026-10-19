package com.hyrrapp.modules.recommendation.cache.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.hyrrapp.modules.recommendation.cache.dto.RecommendationCacheMetricsDto;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionRequest;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionResult;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Enterprise service interface for recommendation Redis caching, TTL policies,
 * cache stampede protection, and operational observability.
 */
public interface RecommendationCacheService {

    /**
     * Retrieves a cached value mapped to the provided type reference.
     */
    <T> Optional<T> get(String cacheKey, TypeReference<T> typeRef, String category);

    /**
     * Retrieves a cached value mapped to the provided class.
     */
    <T> Optional<T> get(String cacheKey, Class<T> clazz, String category);

    /**
     * Stores a computed recommendation payload using category-configured TTL with jitter.
     */
    <T> boolean put(String cacheKey, T data, String category);

    /**
     * Stores a computed recommendation payload with explicit TTL and experiment/ranking metadata.
     */
    <T> boolean put(
            String cacheKey,
            T data,
            String category,
            long customTtlSeconds,
            String rankingVersion,
            String experimentVariant);

    /**
     * Executes single-flight stampede-protected retrieval:
     * 1. Checks cache for existing entry.
     * 2. If missed, acquires a short distributed lock to serialize computation.
     * 3. Re-checks cache (double-checked locking).
     * 4. If still missed, invokes {@code computer}, stores the result in Redis, and releases the lock.
     * 5. If Redis is unavailable or lock fails, executes {@code computer} directly without failing.
     */
    <T> T getOrCompute(
            String cacheKey,
            TypeReference<T> typeRef,
            String category,
            Supplier<T> computer);

    /**
     * Overload for getOrCompute supporting ranking version and experiment variant metadata.
     */
    <T> T getOrCompute(
            String cacheKey,
            TypeReference<T> typeRef,
            String category,
            String rankingVersion,
            String experimentVariant,
            Supplier<T> computer);

    /**
     * Evicts a specific recommendation key.
     */
    boolean evict(String cacheKey);

    /**
     * Evicts recommendation keys matching a pattern.
     */
    void evictPattern(String pattern);

    /**
     * Performs an authorized, targeted eviction according to category, user, or company scopes.
     */
    TargetedCacheEvictionResult evictTargeted(TargetedCacheEvictionRequest request);

    /**
     * Retrieves current operational cache performance metrics.
     */
    RecommendationCacheMetricsDto getMetrics();

    /**
     * Resets cache metrics counters.
     */
    void resetMetrics();
}
