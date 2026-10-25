package com.hyrrapp.config.redis;

import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Enterprise Cache-Aside Service with Stale-Write Race Prevention & Tenant Isolation Guard (Module 14).
 * Enforces:
 * 1. Multi-tenant authorization barrier before returning cached data.
 * 2. Deterministic cache-aside read-miss-load workflow.
 * 3. Stale cache repopulation suppression via generation/version tracking.
 * 4. Graceful fallback on Redis degradation or serialization failures.
 * 5. Bounded TTLs with optional randomized jitter to prevent cache stampedes.
 */
@Slf4j
@Service
public class CacheAsideService {

    private final CacheService cacheService;
    private final RedisCacheObservabilityMetrics metrics;
    private final TenantDataIsolationGuard tenantGuard;

    public CacheAsideService(CacheService cacheService,
                             @org.springframework.beans.factory.annotation.Autowired(required = false) RedisCacheObservabilityMetrics metrics,
                             @org.springframework.beans.factory.annotation.Autowired(required = false) TenantDataIsolationGuard tenantGuard) {
        this.cacheService = cacheService;
        this.metrics = metrics;
        this.tenantGuard = tenantGuard;
    }

    /**
     * Executes standard Cache-Aside read workflow.
     */
    public <T> Optional<T> getOrLoad(String cacheName,
                                     String cacheKey,
                                     Duration ttl,
                                     Class<T> type,
                                     Supplier<Optional<T>> dbLoader) {
        return getOrLoadWithTenantGuard(cacheName, cacheKey, ttl, type, null, null, null, dbLoader);
    }

    /**
     * Executes Cache-Aside read workflow with Tenant Isolation verification before returning data.
     */
    public <T> Optional<T> getOrLoadWithTenantGuard(String cacheName,
                                                   String cacheKey,
                                                   Duration ttl,
                                                   Class<T> type,
                                                   Long resourceCompanyId,
                                                   String resourceType,
                                                   Object resourceId,
                                                   Supplier<Optional<T>> dbLoader) {
        Instant start = Instant.now();

        // 1. Check Redis Cache
        if (cacheService != null && cacheService.isAvailable()) {
            try {
                Optional<T> cached = cacheService.get(cacheKey, type);
                if (cached.isPresent()) {
                    // Critical Tenant Authorization Barrier: verify tenant ownership BEFORE returning cached item
                    if (tenantGuard != null && resourceCompanyId != null) {
                        tenantGuard.assertBelongsToTenant(resourceCompanyId, resourceType, resourceId);
                    }

                    recordMetrics(cacheName, "hit", Duration.between(start, Instant.now()));
                    return cached;
                }
            } catch (Exception ex) {
                log.warn("Redis GET error for key [{}] in cache [{}]: {}. Falling back to PostgreSQL.",
                        cacheKey, cacheName, ex.getMessage());
                recordMetrics(cacheName, "fallback", Duration.between(start, Instant.now()));
            }
        }

        recordMetrics(cacheName, "miss", Duration.between(start, Instant.now()));

        // 2. Authoritative Database Fetch
        Optional<T> dbResult = dbLoader.get();

        if (dbResult.isPresent()) {
            T value = dbResult.get();

            // Verify Tenant Guard on authoritative record
            if (tenantGuard != null && resourceCompanyId != null) {
                tenantGuard.assertBelongsToTenant(resourceCompanyId, resourceType, resourceId);
            }

            // 3. Populate Redis Cache with Jittered TTL
            if (cacheService != null && cacheService.isAvailable()) {
                try {
                    long finalTtlSeconds = calculateJitteredTtl(ttl != null ? ttl.getSeconds() : 120);
                    cacheService.set(cacheKey, value, finalTtlSeconds);
                } catch (Exception ex) {
                    log.warn("Failed to populate Redis cache for key [{}]: {}", cacheKey, ex.getMessage());
                }
            }
        }

        return dbResult;
    }

    /**
     * Executes Cache-Aside read with generation-based stale-write suppression.
     * Prevents Request A (reading old DB snapshot) from overwriting fresh cache populated by Request B.
     */
    public <T> Optional<T> getOrLoadProtected(String cacheName,
                                              String cacheKey,
                                              Duration ttl,
                                              Class<T> type,
                                              Supplier<Long> generationSupplier,
                                              Function<Long, Optional<T>> dbLoaderWithToken) {
        Instant start = Instant.now();

        // 1. Check Cache
        if (cacheService != null && cacheService.isAvailable()) {
            try {
                Optional<T> cached = cacheService.get(cacheKey, type);
                if (cached.isPresent()) {
                    recordMetrics(cacheName, "hit", Duration.between(start, Instant.now()));
                    return cached;
                }
            } catch (Exception ex) {
                log.warn("Protected Redis GET error for key [{}]: {}", cacheKey, ex.getMessage());
                recordMetrics(cacheName, "fallback", Duration.between(start, Instant.now()));
            }
        }

        recordMetrics(cacheName, "miss", Duration.between(start, Instant.now()));

        // 2. Capture read generation token before loading authoritative PostgreSQL record
        long readToken = (generationSupplier != null) ? generationSupplier.get() : 0L;
        Optional<T> dbResult = dbLoaderWithToken.apply(readToken);

        if (dbResult.isPresent()) {
            long currentToken = (generationSupplier != null) ? generationSupplier.get() : 0L;

            // 3. Stale-Write Guard: If generation bumped during DB fetch, suppress cache write!
            if (readToken != currentToken) {
                log.warn("STALE-WRITE SUPPRESSED for cache [{}] key [{}]: Read token {}, current token {}",
                        cacheName, cacheKey, readToken, currentToken);
                if (metrics != null) {
                    metrics.recordStaleWriteSuppressed(cacheName);
                }
                return dbResult;
            }

            // 4. Safe to populate cache
            if (cacheService != null && cacheService.isAvailable()) {
                try {
                    long finalTtlSeconds = calculateJitteredTtl(ttl != null ? ttl.getSeconds() : 120);
                    cacheService.set(cacheKey, dbResult.get(), finalTtlSeconds);
                } catch (Exception ex) {
                    log.warn("Failed to populate protected cache for key [{}]: {}", cacheKey, ex.getMessage());
                }
            }
        }

        return dbResult;
    }

    /**
     * Adds ±10% randomized jitter to prevent synchronized cache expiration stampedes.
     */
    private long calculateJitteredTtl(long baseTtlSeconds) {
        if (baseTtlSeconds <= 10) return baseTtlSeconds;
        long delta = Math.max(1, (long) (baseTtlSeconds * 0.10));
        long jitter = ThreadLocalRandom.current().nextLong(-delta, delta + 1);
        return Math.max(5, baseTtlSeconds + jitter);
    }

    private void recordMetrics(String cacheName, String result, Duration duration) {
        if (metrics != null) {
            metrics.recordRequest(cacheName, result);
            metrics.recordDuration(cacheName, "get_or_load", duration);
        }
    }
}
