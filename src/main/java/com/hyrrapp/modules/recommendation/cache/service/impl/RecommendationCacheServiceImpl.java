package com.hyrrapp.modules.recommendation.cache.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.LockService;
import com.hyrrapp.modules.recommendation.cache.config.RecommendationCacheProperties;
import com.hyrrapp.modules.recommendation.cache.dto.RecommendationCacheMetricsDto;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionRequest;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionResult;
import com.hyrrapp.modules.recommendation.cache.model.RecommendationCacheEnvelope;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheKeyBuilder;
import com.hyrrapp.modules.recommendation.cache.service.RecommendationCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Enterprise implementation of RecommendationCacheService.
 * Features:
 * - Versioned serialization via RecommendationCacheEnvelope
 * - Configurable category TTLs with bounded jitter
 * - Distributed stampede protection with double-checked locking
 * - Graceful fallback to database computation upon Redis unavailability
 * - Low-cardinality thread-safe metrics telemetry
 */
@Service
@Slf4j
public class RecommendationCacheServiceImpl implements RecommendationCacheService {

    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final ObjectProvider<LockService> lockServiceProvider;
    private final RecommendationCacheProperties cacheProperties;
    private final RecommendationCacheKeyBuilder keyBuilder;
    private final CacheInvalidationService cacheInvalidationService;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics operationalMetrics;

    // --- Operational Metrics Counters ---
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong totalHits = new AtomicLong(0);
    private final AtomicLong totalMisses = new AtomicLong(0);
    private final AtomicLong totalWrites = new AtomicLong(0);
    private final AtomicLong totalEvictions = new AtomicLong(0);
    private final AtomicLong totalRedisErrors = new AtomicLong(0);

    private final AtomicLong totalStampedeLocksAcquired = new AtomicLong(0);
    private final AtomicLong totalStampedeLocksContended = new AtomicLong(0);

    private final AtomicLong totalReadTimeMs = new AtomicLong(0);
    private final AtomicLong totalWriteTimeMs = new AtomicLong(0);

    private final ConcurrentMap<String, AtomicLong> categoryHits = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, AtomicLong> categoryMisses = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, AtomicLong> categoryWrites = new ConcurrentHashMap<>();

    public RecommendationCacheServiceImpl(
            ObjectProvider<CacheService> cacheServiceProvider,
            ObjectProvider<LockService> lockServiceProvider,
            RecommendationCacheProperties cacheProperties,
            RecommendationCacheKeyBuilder keyBuilder,
            CacheInvalidationService cacheInvalidationService,
            ObjectMapper objectMapper) {
        this.cacheServiceProvider = cacheServiceProvider;
        this.lockServiceProvider = lockServiceProvider;
        this.cacheProperties = cacheProperties;
        this.keyBuilder = keyBuilder;
        this.cacheInvalidationService = cacheInvalidationService;
        this.objectMapper = objectMapper;
    }

    @Override
    public <T> Optional<T> get(String cacheKey, TypeReference<T> typeRef, String category) {
        if (!isCachingActive() || cacheKey == null) {
            return Optional.empty();
        }

        totalRequests.incrementAndGet();
        if (operationalMetrics != null) {
            operationalMetrics.recordRequest(category);
        }
        long startTime = System.currentTimeMillis();
        String catKey = normalizeCategory(category);

        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService == null || !cacheService.isAvailable()) {
            recordMiss(catKey);
            return Optional.empty();
        }

        try {
            Optional<String> jsonOpt = cacheService.getString(cacheKey);
            long elapsed = System.currentTimeMillis() - startTime;
            totalReadTimeMs.addAndGet(elapsed);

            if (jsonOpt.isPresent()) {
                RecommendationCacheEnvelope<T> envelope = objectMapper.readValue(
                        jsonOpt.get(),
                        objectMapper.getTypeFactory().constructParametricType(
                                RecommendationCacheEnvelope.class,
                                objectMapper.constructType(typeRef.getType())
                        )
                );

                if (envelope != null && !envelope.isExpired()) {
                    if (envelope.isEmptyResult()) {
                        log.debug("Negative cache hit for key [{}]", cacheKey);
                        recordHit(catKey);
                        return Optional.empty();
                    }
                    recordHit(catKey);
                    log.debug("Cache hit for key [{}] in {}ms", cacheKey, elapsed);
                    return Optional.ofNullable(envelope.getData());
                }
            }

            recordMiss(catKey);
            return Optional.empty();

        } catch (Exception ex) {
            totalRedisErrors.incrementAndGet();
            log.warn("Redis GET failed for key [{}]: {}. Falling back to source computation.", cacheKey, ex.getMessage());
            recordMiss(catKey);
            return Optional.empty();
        }
    }

    @Override
    public <T> Optional<T> get(String cacheKey, Class<T> clazz, String category) {
        if (!isCachingActive() || cacheKey == null) {
            return Optional.empty();
        }

        totalRequests.incrementAndGet();
        if (operationalMetrics != null) {
            operationalMetrics.recordRequest(category);
        }
        long startTime = System.currentTimeMillis();
        String catKey = normalizeCategory(category);

        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService == null || !cacheService.isAvailable()) {
            recordMiss(catKey);
            return Optional.empty();
        }

        try {
            Optional<String> jsonOpt = cacheService.getString(cacheKey);
            long elapsed = System.currentTimeMillis() - startTime;
            totalReadTimeMs.addAndGet(elapsed);

            if (jsonOpt.isPresent()) {
                RecommendationCacheEnvelope<T> envelope = objectMapper.readValue(
                        jsonOpt.get(),
                        objectMapper.getTypeFactory().constructParametricType(RecommendationCacheEnvelope.class, clazz)
                );

                if (envelope != null && !envelope.isExpired()) {
                    if (envelope.isEmptyResult()) {
                        log.debug("Negative cache hit for key [{}]", cacheKey);
                        recordHit(catKey);
                        return Optional.empty();
                    }
                    recordHit(catKey);
                    return Optional.ofNullable(envelope.getData());
                }
            }

            recordMiss(catKey);
            return Optional.empty();

        } catch (Exception ex) {
            totalRedisErrors.incrementAndGet();
            log.warn("Redis GET failed for key [{}]: {}. Falling back to source computation.", cacheKey, ex.getMessage());
            recordMiss(catKey);
            return Optional.empty();
        }
    }

    @Override
    public <T> boolean put(String cacheKey, T data, String category) {
        long ttlSeconds = (cacheProperties != null)
                ? cacheProperties.computeTtlWithJitter(category)
                : 1800L;
        return put(cacheKey, data, category, ttlSeconds, "default", "control");
    }

    @Override
    public <T> boolean put(
            String cacheKey,
            T data,
            String category,
            long customTtlSeconds,
            String rankingVersion,
            String experimentVariant) {

        if (!isCachingActive() || cacheKey == null) {
            return false;
        }

        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService == null || !cacheService.isAvailable()) {
            return false;
        }

        long startTime = System.currentTimeMillis();
        String catKey = normalizeCategory(category);

        try {
            RecommendationCacheEnvelope<T> envelope;
            if (data == null) {
                long emptyTtl = (cacheProperties != null) ? cacheProperties.getEmptyResultSeconds() : 120L;
                envelope = RecommendationCacheEnvelope.empty(category, cacheKey, emptyTtl);
            } else {
                envelope = RecommendationCacheEnvelope.of(
                        category,
                        cacheKey,
                        data,
                        customTtlSeconds,
                        rankingVersion,
                        experimentVariant
                );
            }

            String json = objectMapper.writeValueAsString(envelope);
            boolean success = cacheService.setString(cacheKey, json, envelope.getTtlSeconds());

            long elapsed = System.currentTimeMillis() - startTime;
            totalWriteTimeMs.addAndGet(elapsed);

            if (success) {
                totalWrites.incrementAndGet();
                categoryWrites.computeIfAbsent(catKey, k -> new AtomicLong(0)).incrementAndGet();
                log.debug("Persisted recommendation cache for key [{}] with TTL {}s", cacheKey, envelope.getTtlSeconds());
            }
            return success;

        } catch (Exception ex) {
            totalRedisErrors.incrementAndGet();
            log.warn("Failed persisting recommendation cache key [{}]: {}", cacheKey, ex.getMessage());
            return false;
        }
    }

    @Override
    public <T> T getOrCompute(
            String cacheKey,
            TypeReference<T> typeRef,
            String category,
            Supplier<T> computer) {
        return getOrCompute(cacheKey, typeRef, category, "default", "control", computer);
    }

    @Override
    public <T> T getOrCompute(
            String cacheKey,
            TypeReference<T> typeRef,
            String category,
            String rankingVersion,
            String experimentVariant,
            Supplier<T> computer) {

        if (computer == null) {
            throw new IllegalArgumentException("Computation supplier cannot be null");
        }

        // 1. Fast Path: Check existing cache
        Optional<T> cached = get(cacheKey, typeRef, category);
        if (cached.isPresent()) {
            return cached.get();
        }

        // 2. If caching or lock disabled, compute directly
        if (!isCachingActive() || cacheProperties == null || !cacheProperties.isStampedeLockEnabled()) {
            T freshData = computer.get();
            put(cacheKey, freshData, category, cacheProperties != null ? cacheProperties.computeTtlWithJitter(category) : 1800L, rankingVersion, experimentVariant);
            return freshData;
        }

        // 3. Cache Stampede Protection: Single-Flight via Redis Lock
        LockService lockService = lockServiceProvider.getIfAvailable();
        if (lockService == null) {
            T freshData = computer.get();
            put(cacheKey, freshData, category, cacheProperties.computeTtlWithJitter(category), rankingVersion, experimentVariant);
            return freshData;
        }

        String lockKey = keyBuilder.buildStampedeLockKey(cacheKey);
        AutoCloseable lockHandle = null;

        try {
            lockHandle = lockService.acquireLock("rec", lockKey, cacheProperties.getStampedeLockTtlSeconds());

            if (lockHandle != null) {
                totalStampedeLocksAcquired.incrementAndGet();

                // Double-checked locking: recheck cache inside lock
                Optional<T> recheckCached = get(cacheKey, typeRef, category);
                if (recheckCached.isPresent()) {
                    return recheckCached.get();
                }

                // Compute fresh data under serialization lock
                T computed = computer.get();
                put(cacheKey, computed, category, cacheProperties.computeTtlWithJitter(category), rankingVersion, experimentVariant);
                return computed;

            } else {
                // Lock contention: another worker is computing
                totalStampedeLocksContended.incrementAndGet();
                log.debug("Stampede lock contention on key [{}]. Waiting {}ms before fallback.",
                        cacheKey, cacheProperties.getStampedeLockWaitMs());

                try {
                    Thread.sleep(cacheProperties.getStampedeLockWaitMs());
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }

                // Re-check cache after wait
                Optional<T> postWaitCached = get(cacheKey, typeRef, category);
                if (postWaitCached.isPresent()) {
                    return postWaitCached.get();
                }

                // If still absent after wait, compute directly as fallback
                return computer.get();
            }

        } catch (Exception ex) {
            totalRedisErrors.incrementAndGet();
            log.warn("Stampede lock handling encountered error for key [{}]: {}. Executing direct computation fallback.",
                    cacheKey, ex.getMessage());
            return computer.get();

        } finally {
            if (lockHandle != null) {
                try {
                    lockHandle.close();
                } catch (Exception closeEx) {
                    log.warn("Failed to release stampede lock for key [{}]: {}", cacheKey, closeEx.getMessage());
                }
            }
        }
    }

    @Override
    public boolean evict(String cacheKey) {
        if (cacheKey == null) return false;
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService == null || !cacheService.isAvailable()) {
            return false;
        }
        try {
            boolean deleted = cacheService.delete(cacheKey);
            if (deleted) {
                totalEvictions.incrementAndGet();
                log.debug("Evicted recommendation cache key: {}", cacheKey);
            }
            return deleted;
        } catch (Exception ex) {
            totalRedisErrors.incrementAndGet();
            log.warn("Failed to evict cache key [{}]: {}", cacheKey, ex.getMessage());
            return false;
        }
    }

    @Override
    public void evictPattern(String pattern) {
        if (pattern == null || pattern.isBlank()) return;
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService == null || !cacheService.isAvailable()) return;

        try {
            cacheService.deletePattern(pattern);
            totalEvictions.incrementAndGet();
            log.debug("Evicted recommendation cache pattern: {}", pattern);
        } catch (Exception ex) {
            totalRedisErrors.incrementAndGet();
            log.warn("Failed to evict pattern [{}]: {}", pattern, ex.getMessage());
        }
    }

    @Override
    public TargetedCacheEvictionResult evictTargeted(TargetedCacheEvictionRequest request) {
        long startTime = System.currentTimeMillis();
        List<String> evictedPatterns = new ArrayList<>();

        if (request == null) {
            return TargetedCacheEvictionResult.builder()
                    .status("FAILED")
                    .message("Request cannot be null")
                    .executionTimeMs(0)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        String cat = request.getCategory() != null ? request.getCategory().toUpperCase() : "ALL";
        Long userId = request.getUserId();
        Long companyId = request.getCompanyId();

        // Selective eviction branches
        if (userId != null) {
            if ("JOBS".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateJobRecommendations(userId);
                evictedPatterns.add("hirr:rec:jobs:" + userId + ":*");
            }
            if ("COMPANIES".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateCompanyRecommendations(userId);
                evictedPatterns.add("hirr:rec:companies:" + userId + ":*");
            }
            if ("PEOPLE".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidatePeopleRecommendations(userId);
                evictedPatterns.add("hirr:rec:people:" + userId + ":*");
            }
            if ("SKILLS".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateSkillRecommendations(userId);
                evictedPatterns.add("hirr:rec:skills:" + userId + ":*");
            }
            if ("UNIFIED".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateUnifiedFeed(userId);
                evictedPatterns.add("hirr:rec:unified:feed:u:" + userId + ":*");
            }
            cacheInvalidationService.invalidateUserInterestProfile(userId);
            evictedPatterns.add("hirr:rec:profile:user:" + userId);
        }

        if (companyId != null) {
            if ("CANDIDATES".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateCandidateDiscovery(companyId);
                evictedPatterns.add("hirr:rec:cand:disc:c:" + companyId + ":*");
            }
            if ("HIRING_ACTIONS".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateHiringActions(null, companyId);
                evictedPatterns.add("hirr:rec:act:c:" + companyId + ":*");
            }
            if ("INTERVIEW_PREPARATION".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateInterviewPrep(null, companyId);
                evictedPatterns.add("hirr:rec:iprep:c:" + companyId + ":*");
            }
            if ("RANKING".equals(cat) || "ALL".equals(cat)) {
                cacheInvalidationService.invalidateRankingCache(companyId);
                evictedPatterns.add("hirr:rec:ranking:config:c:" + companyId);
            }
        }

        if (request.getKeyPrefix() != null && !request.getKeyPrefix().isBlank()) {
            keyBuilder.validateKey(request.getKeyPrefix().replace("*", "wildcard"));
            evictPattern(request.getKeyPrefix());
            evictedPatterns.add(request.getKeyPrefix());
        }

        long elapsed = System.currentTimeMillis() - startTime;
        totalEvictions.addAndGet(evictedPatterns.size());

        return TargetedCacheEvictionResult.builder()
                .status("PROCESSED")
                .category(cat)
                .userId(userId)
                .companyId(companyId)
                .evictedPatterns(evictedPatterns)
                .executionTimeMs(elapsed)
                .timestamp(LocalDateTime.now())
                .message("Targeted recommendation cache eviction successfully executed")
                .build();
    }

    @Override
    public RecommendationCacheMetricsDto getMetrics() {
        long reqs = totalRequests.get();
        long hits = totalHits.get();
        long misses = totalMisses.get();
        double ratio = (reqs > 0) ? ((double) hits / reqs) * 100.0 : 0.0;

        long readTime = totalReadTimeMs.get();
        long writeTime = totalWriteTimeMs.get();
        long writes = totalWrites.get();

        double avgRead = (reqs > 0) ? (double) readTime / reqs : 0.0;
        double avgWrite = (writes > 0) ? (double) writeTime / writes : 0.0;

        Map<String, Long> cHits = new HashMap<>();
        categoryHits.forEach((k, v) -> cHits.put(k, v.get()));

        Map<String, Long> cMisses = new HashMap<>();
        categoryMisses.forEach((k, v) -> cMisses.put(k, v.get()));

        Map<String, Long> cWrites = new HashMap<>();
        categoryWrites.forEach((k, v) -> cWrites.put(k, v.get()));

        return RecommendationCacheMetricsDto.builder()
                .totalRequests(reqs)
                .totalHits(hits)
                .totalMisses(misses)
                .hitRatioPercent(Math.round(ratio * 100.0) / 100.0)
                .totalWrites(writes)
                .totalEvictions(totalEvictions.get())
                .totalRedisErrors(totalRedisErrors.get())
                .totalStampedeLocksAcquired(totalStampedeLocksAcquired.get())
                .totalStampedeLocksContended(totalStampedeLocksContended.get())
                .averageReadLatencyMs(Math.round(avgRead * 100.0) / 100.0)
                .averageWriteLatencyMs(Math.round(avgWrite * 100.0) / 100.0)
                .categoryHits(cHits)
                .categoryMisses(cMisses)
                .categoryWrites(cWrites)
                .recordedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public void resetMetrics() {
        totalRequests.set(0);
        totalHits.set(0);
        totalMisses.set(0);
        totalWrites.set(0);
        totalEvictions.set(0);
        totalRedisErrors.set(0);
        totalStampedeLocksAcquired.set(0);
        totalStampedeLocksContended.set(0);
        totalReadTimeMs.set(0);
        totalWriteTimeMs.set(0);
        categoryHits.clear();
        categoryMisses.clear();
        categoryWrites.clear();
        log.info("Reset recommendation cache performance metrics");
    }

    private boolean isCachingActive() {
        return cacheProperties == null || cacheProperties.isEnabled();
    }

    private void recordHit(String category) {
        totalHits.incrementAndGet();
        categoryHits.computeIfAbsent(category, k -> new AtomicLong(0)).incrementAndGet();
        if (operationalMetrics != null) {
            operationalMetrics.recordCacheHit(category);
        }
    }

    private void recordMiss(String category) {
        totalMisses.incrementAndGet();
        categoryMisses.computeIfAbsent(category, k -> new AtomicLong(0)).incrementAndGet();
        if (operationalMetrics != null) {
            operationalMetrics.recordCacheMiss(category);
        }
    }

    public void setOperationalMetrics(com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics operationalMetrics) {
        this.operationalMetrics = operationalMetrics;
    }

    private String normalizeCategory(String category) {
        return (category != null && !category.isBlank()) ? category.trim().toUpperCase() : "GENERAL";
    }
}
