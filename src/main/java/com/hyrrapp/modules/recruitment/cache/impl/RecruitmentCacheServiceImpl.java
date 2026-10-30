package com.hyrrapp.modules.recruitment.cache.impl;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisCacheObservabilityMetrics;
import com.hyrrapp.modules.recruitment.cache.RecruitmentCacheKeyService;
import com.hyrrapp.modules.recruitment.cache.RecruitmentCacheService;
import com.hyrrapp.modules.recruitment.cache.RecruitmentCacheTtlPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentCacheServiceImpl implements RecruitmentCacheService {

    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final ObjectProvider<RedisCacheObservabilityMetrics> observabilityMetricsProvider;
    private final RecruitmentCacheKeyService keyService;
    private final RecruitmentCacheTtlPolicy ttlPolicy;

    @Override
    public <T> T getOrCompute(String key, Class<T> returnType, long baseTtlSeconds, Supplier<T> databaseLoader) {
        if (databaseLoader == null) {
            throw new IllegalArgumentException("databaseLoader must not be null");
        }

        CacheService cacheService = getCacheService();
        if (cacheService == null || !cacheService.isAvailable()) {
            recordMetric("recruitment", "bypass");
            return databaseLoader.get();
        }

        long startNs = System.nanoTime();
        try {
            Optional<T> cachedValue = cacheService.get(key, returnType);
            if (cachedValue.isPresent()) {
                recordMetric("recruitment", "hit");
                recordDuration("recruitment", "get_hit", System.nanoTime() - startNs);
                log.debug("Recruitment cache HIT for key [{}]", key);
                return cachedValue.get();
            }
        } catch (Exception ex) {
            log.warn("Recruitment cache retrieval failure for key [{}]: {}. Falling back to database.", key, ex.getMessage());
            recordMetric("recruitment", "error");
        }

        // Cache Miss or Error: Load from authoritative PostgreSQL database
        recordMetric("recruitment", "miss");
        T loadedValue = databaseLoader.get();
        if (loadedValue != null) {
            long jitteredTtl = ttlPolicy.computeJitteredTtl(baseTtlSeconds);
            putAsync(key, loadedValue, jitteredTtl);
        }
        recordDuration("recruitment", "get_miss", System.nanoTime() - startNs);
        return loadedValue;
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> returnType) {
        CacheService cacheService = getCacheService();
        if (cacheService == null || !cacheService.isAvailable()) {
            return Optional.empty();
        }
        try {
            return cacheService.get(key, returnType);
        } catch (Exception ex) {
            log.warn("Cache get failed for key [{}]: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, Object value, long baseTtlSeconds) {
        if (value == null) return;
        CacheService cacheService = getCacheService();
        if (cacheService == null || !cacheService.isAvailable()) return;

        long jitteredTtl = ttlPolicy.computeJitteredTtl(baseTtlSeconds);
        try {
            cacheService.set(key, value, jitteredTtl);
            log.debug("Cached key [{}] with TTL {}s", key, jitteredTtl);
        } catch (Exception ex) {
            log.warn("Failed to put key [{}] in cache: {}", key, ex.getMessage());
        }
    }

    @Override
    public void evict(String key) {
        CacheService cacheService = getCacheService();
        if (cacheService == null || !cacheService.isAvailable()) return;

        try {
            cacheService.delete(key);
            log.debug("Evicted cache key [{}]", key);
        } catch (Exception ex) {
            log.warn("Failed to evict key [{}]: {}", key, ex.getMessage());
        }
    }

    @Override
    public void evictTenantRecruitmentCaches(Long tenantId) {
        if (tenantId == null || tenantId <= 0) return;
        CacheService cacheService = getCacheService();
        if (cacheService == null || !cacheService.isAvailable()) return;

        String pattern = keyService.getTenantPattern(tenantId);
        try {
            cacheService.deletePattern(pattern);
            recordInvalidation("recruitment_tenant", "success");
            log.debug("Evicted tenant recruitment caches matching pattern [{}]", pattern);
        } catch (Exception ex) {
            recordInvalidation("recruitment_tenant", "failure");
            log.warn("Failed to evict tenant caches matching [{}]: {}", pattern, ex.getMessage());
        }
    }

    @Override
    public void evictJobCaches(Long tenantId, Long jobId) {
        if (tenantId == null || tenantId <= 0) return;
        CacheService cacheService = getCacheService();
        if (cacheService == null || !cacheService.isAvailable()) return;

        String pattern = keyService.getJobPattern(tenantId, jobId);
        try {
            cacheService.deletePattern(pattern);
            recordInvalidation("recruitment_job", "success");
            log.debug("Evicted job recruitment caches matching pattern [{}]", pattern);
        } catch (Exception ex) {
            recordInvalidation("recruitment_job", "failure");
            log.warn("Failed to evict job caches matching [{}]: {}", pattern, ex.getMessage());
        }
    }

    @Override
    public boolean isAvailable() {
        CacheService cacheService = getCacheService();
        return cacheService != null && cacheService.isAvailable();
    }

    private void putAsync(String key, Object value, long ttlSeconds) {
        try {
            CacheService cacheService = getCacheService();
            if (cacheService != null && cacheService.isAvailable()) {
                cacheService.set(key, value, ttlSeconds);
            }
        } catch (Exception ex) {
            log.warn("Asynchronous cache put failed for key [{}]: {}", key, ex.getMessage());
        }
    }

    private CacheService getCacheService() {
        return cacheServiceProvider.getIfAvailable();
    }

    private void recordMetric(String cacheName, String result) {
        RedisCacheObservabilityMetrics metrics = observabilityMetricsProvider.getIfAvailable();
        if (metrics != null) {
            metrics.recordRequest(cacheName, result);
        }
    }

    private void recordDuration(String cacheName, String operation, long elapsedNanos) {
        RedisCacheObservabilityMetrics metrics = observabilityMetricsProvider.getIfAvailable();
        if (metrics != null) {
            metrics.recordDuration(cacheName, operation, Duration.ofNanos(elapsedNanos));
        }
    }

    private void recordInvalidation(String cacheName, String status) {
        RedisCacheObservabilityMetrics metrics = observabilityMetricsProvider.getIfAvailable();
        if (metrics != null) {
            metrics.recordInvalidation(cacheName, status);
        }
    }
}

