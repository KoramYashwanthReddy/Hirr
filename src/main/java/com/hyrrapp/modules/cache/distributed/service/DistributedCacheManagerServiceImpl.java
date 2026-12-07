package com.hyrrapp.modules.cache.distributed.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.InvalidationFailureTracker;
import com.hyrrapp.config.redis.RedisCacheObservabilityMetrics;
import com.hyrrapp.modules.cache.distributed.dto.*;
import com.hyrrapp.modules.cache.distributed.enums.InvalidationStatus;
import com.hyrrapp.modules.cache.distributed.repository.DistributedCacheInvalidationEventRepository;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

@Slf4j
@Service
public class DistributedCacheManagerServiceImpl implements DistributedCacheManagerService {

    private static final String NEGATIVE_CACHE_SENTINEL = "__HYRR_NEGATIVE_SENTINEL__";

    private final DistributedCachePolicyService policyService;
    private final CacheService cacheService;
    private final ObjectProvider<RedisCacheObservabilityMetrics> observabilityMetricsProvider;
    private final ObjectProvider<InvalidationFailureTracker> failureTrackerProvider;
    private final DistributedCacheInvalidationEventRepository invalidationRepository;
    private final ObjectMapper objectMapper;

    // Coalescing map for cache stampede protection
    private final ConcurrentHashMap<String, CompletableFuture<Optional<?>>> inFlightLoads = new ConcurrentHashMap<>();

    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong cacheHits = new AtomicLong(0);
    private final AtomicLong cacheMisses = new AtomicLong(0);
    private final AtomicLong cacheFallbacks = new AtomicLong(0);
    private final AtomicLong staleWritesSuppressed = new AtomicLong(0);
    private final AtomicLong invalidationOperations = new AtomicLong(0);

    public DistributedCacheManagerServiceImpl(DistributedCachePolicyService policyService,
                                             CacheService cacheService,
                                             ObjectProvider<RedisCacheObservabilityMetrics> observabilityMetricsProvider,
                                             ObjectProvider<InvalidationFailureTracker> failureTrackerProvider,
                                             DistributedCacheInvalidationEventRepository invalidationRepository,
                                             ObjectMapper objectMapper) {
        this.policyService = policyService;
        this.cacheService = cacheService;
        this.observabilityMetricsProvider = observabilityMetricsProvider;
        this.failureTrackerProvider = failureTrackerProvider;
        this.invalidationRepository = invalidationRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public String buildKey(String service, String domain, String version, String tenantId, String resourceKey) {
        String safeService = (service != null && !service.isBlank()) ? service.trim().toLowerCase() : "core";
        String safeDomain = (domain != null && !domain.isBlank()) ? domain.trim().toLowerCase() : "general";
        String safeVersion = (version != null && !version.isBlank()) ? version.trim().toLowerCase() : "v1";
        String safeTenant = (tenantId != null && !tenantId.isBlank()) ? "tenant:" + tenantId.trim() : "global";
        String safeResource = (resourceKey != null && !resourceKey.isBlank()) ? resourceKey.trim() : "all";

        return String.format("hirr:%s:%s:%s:%s:%s", safeService, safeDomain, safeVersion, safeTenant, safeResource);
    }

    @Override
    public <T> CacheReadResult<T> getOrLoad(String namespace,
                                            String resourceKey,
                                            String tenantId,
                                            Class<T> type,
                                            Supplier<Optional<T>> dbLoader) {
        return getOrLoadWithVersion(namespace, resourceKey, tenantId, null, type, dbLoader);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> CacheReadResult<T> getOrLoadWithVersion(String namespace,
                                                       String resourceKey,
                                                       String tenantId,
                                                       Long expectedVersion,
                                                       Class<T> type,
                                                       Supplier<Optional<T>> dbLoader) {
        totalRequests.incrementAndGet();

        // 1. Fetch policy
        DistributedCachePolicyDto policy = policyService.getPolicy(namespace)
                .orElse(DistributedCachePolicyDto.builder()
                        .namespace(namespace)
                        .defaultTtlSeconds(300L)
                        .maxTtlSeconds(3600L)
                        .jitterRatio(new BigDecimal("0.15"))
                        .allowNegativeCaching(false)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(tenantId != null)
                        .status("ACTIVE")
                        .build());

        if (!"ACTIVE".equalsIgnoreCase(policy.getStatus())) {
            // Namespace disabled: load directly from DB
            return loadDirectFromDb(dbLoader, namespace, resourceKey, true);
        }
        if (Boolean.TRUE.equals(policy.getTenantIsolated()) && (tenantId == null || tenantId.isBlank())) {
            // A missing tenant must never be interpreted as the shared global partition.
            return loadDirectFromDb(dbLoader, namespace, resourceKey, true);
        }

        // 2. Build canonical cache key
        String tenantScope = (Boolean.TRUE.equals(policy.getTenantIsolated()) && tenantId != null) ? "tenant:" + tenantId : "global";
        String cacheKey = String.format("%s:%s:%s", namespace, tenantScope, resourceKey);

        // Security check: ensure no sensitive tokens or raw credentials in key
        assertKeySecurity(cacheKey);

        // 3. Try Redis read
        try {
            Optional<Object> cachedOpt = cacheService.get(cacheKey, Object.class);
            if (cachedOpt.isPresent()) {
                Object cachedObj = cachedOpt.get();

                // Check negative caching sentinel
                if (NEGATIVE_CACHE_SENTINEL.equals(cachedObj)) {
                    if (expectedVersion != null) {
                        return executeCoalescedDbLoad(cacheKey, namespace, policy, type, dbLoader, expectedVersion);
                    }
                    cacheHits.incrementAndGet();
                    recordMetric(namespace, "HIT_NEGATIVE");
                    return CacheReadResult.<T>builder()
                            .key(cacheKey)
                            .hit(true)
                            .value(null)
                            .build();
                }

                // Version / generation check if expectedVersion provided
                if (expectedVersion != null) {
                    if (!(cachedObj instanceof VersionedCacheWrapper wrapper)
                            || wrapper.getVersion() == null || wrapper.getVersion() < expectedVersion
                            || !type.isInstance(wrapper.getData())) {
                        // Unversioned, stale, or incompatible values cannot satisfy a versioned read.
                        staleWritesSuppressed.incrementAndGet();
                        recordMetric(namespace, "STALE_SUPPRESSED");
                        return executeCoalescedDbLoad(cacheKey, namespace, policy, type, dbLoader, expectedVersion);
                    }
                    T val = type.cast(wrapper.getData());
                    cacheHits.incrementAndGet();
                    recordMetric(namespace, "HIT");
                    return CacheReadResult.<T>builder()
                            .key(cacheKey)
                            .hit(true)
                            .generation(wrapper.getVersion())
                            .value(val)
                            .build();
                } else {
                    T val;
                    if (type.isInstance(cachedObj)) {
                        val = (T) cachedObj;
                    } else {
                        val = objectMapper.convertValue(cachedObj, type);
                    }
                    cacheHits.incrementAndGet();
                    recordMetric(namespace, "HIT");
                    return CacheReadResult.<T>builder()
                            .key(cacheKey)
                            .hit(true)
                            .value(val)
                            .build();
                }
            }
        } catch (Exception ex) {
            log.warn("Redis read exception for key [{}]. Falling back to DB: {}", cacheKey, ex.getMessage());
            cacheFallbacks.incrementAndGet();
            recordMetric(namespace, "FALLBACK");
            return loadDirectFromDb(dbLoader, namespace, resourceKey, false);
        }

        // 4. Cache Miss - Execute Coalesced Load
        cacheMisses.incrementAndGet();
        recordMetric(namespace, "MISS");
        return executeCoalescedDbLoad(cacheKey, namespace, policy, type, dbLoader, expectedVersion);
    }

    @SuppressWarnings("unchecked")
    private <T> CacheReadResult<T> executeCoalescedDbLoad(String cacheKey,
                                                          String namespace,
                                                          DistributedCachePolicyDto policy,
                                                          Class<T> type,
                                                          Supplier<Optional<T>> dbLoader,
                                                          Long version) {
        String loadKey = cacheKey + ":generation:" + (version == null ? "unversioned" : version);
        CompletableFuture<Optional<?>> future = inFlightLoads.computeIfAbsent(loadKey, k -> CompletableFuture.supplyAsync(() -> {
            try {
                return (Optional<Object>) (Optional<?>) dbLoader.get();
            } catch (Exception ex) {
                log.error("Error executing DB loader for cache key [{}]: {}", k, ex.getMessage(), ex);
                throw new CompletionException(ex);
            }
        }));

        try {
            Optional<?> loadedOpt = future.get(5, TimeUnit.SECONDS);

            if (loadedOpt.isPresent()) {
                T value = (T) loadedOpt.get();
                Duration ttl = calculateJitteredTtl(policy);

                Object payloadToStore = (version != null) ? new VersionedCacheWrapper(value, version, Instant.now().toEpochMilli()) : value;
                try {
                    cacheService.set(cacheKey, payloadToStore, ttl.toSeconds());
                } catch (Exception ex) {
                    log.warn("Failed to set Redis cache for key [{}]: {}", cacheKey, ex.getMessage());
                }

                return CacheReadResult.<T>builder()
                        .key(cacheKey)
                        .miss(true)
                        .value(value)
                        .generation(version)
                        .build();
            } else {
                // Not found in DB
                if (version == null && Boolean.TRUE.equals(policy.getAllowNegativeCaching())) {
                    long negTtl = policy.getNegativeTtlSeconds() != null ? policy.getNegativeTtlSeconds() : 60L;
                    try {
                        cacheService.set(cacheKey, NEGATIVE_CACHE_SENTINEL, negTtl);
                    } catch (Exception ex) {
                        log.warn("Failed to set negative cache sentinel for [{}]: {}", cacheKey, ex.getMessage());
                    }
                }
                return CacheReadResult.<T>builder()
                        .key(cacheKey)
                        .miss(true)
                        .value(null)
                        .build();
            }
        } catch (Exception ex) {
            log.warn("Exception during coalesced DB load for key [{}]: {}", cacheKey, ex.getMessage());
            cacheFallbacks.incrementAndGet();
            return loadDirectFromDb(dbLoader, namespace, cacheKey, false);
        } finally {
            inFlightLoads.remove(loadKey, future);
        }
    }

    private <T> CacheReadResult<T> loadDirectFromDb(Supplier<Optional<T>> dbLoader, String namespace, String key, boolean intentionalBypass) {
        try {
            Optional<T> res = dbLoader.get();
            return CacheReadResult.<T>builder()
                    .key(key)
                    .fallback(!intentionalBypass)
                    .miss(true)
                    .value(res.orElse(null))
                    .build();
        } catch (Exception ex) {
            log.error("Direct DB load failed for key [{}]: {}", key, ex.getMessage());
            return CacheReadResult.<T>builder()
                    .key(key)
                    .fallback(true)
                    .miss(true)
                    .value(null)
                    .build();
        }
    }

    @Override
    public boolean evictTargeted(TargetedEvictionRequest request) {
        if (request == null || request.getNamespace() == null || request.getNamespace().isBlank()) {
            throw new IllegalArgumentException("Eviction request namespace cannot be blank");
        }
        if (request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new IllegalArgumentException("Eviction requires explicit justification reason (min 5 chars)");
        }

        DistributedCachePolicyDto policy = policyService.getPolicy(request.getNamespace())
                .orElseThrow(() -> new IllegalArgumentException("Cache namespace not found in policy registry: " + request.getNamespace()));

        if (!Boolean.TRUE.equals(policy.getEvictionEligible())) {
            throw new IllegalStateException("Namespace [" + request.getNamespace() + "] is not marked eviction-eligible");
        }
        if (request.getTenantId() != null && !request.getTenantId().isBlank()
                && !request.getTenantId().matches("[A-Za-z0-9._-]{1,64}")) {
            throw new IllegalArgumentException("Tenant identifier contains invalid cache pattern characters");
        }

        String pattern;
        if (request.getCacheKeyPattern() != null && !request.getCacheKeyPattern().isBlank()) {
            pattern = request.getCacheKeyPattern().trim();
            // Safeguard against unbounded flush or wiping entire redis
            if (pattern.equals("*") || pattern.equals("hirr:*") || pattern.startsWith("*")) {
                pattern = request.getNamespace() + ":*";
            }
        } else if (request.getTenantId() != null && !request.getTenantId().isBlank()) {
            pattern = String.format("%s:tenant:%s:*", request.getNamespace(), request.getTenantId().trim());
        } else {
            pattern = request.getNamespace() + ":*";
        }
        if (!pattern.startsWith(request.getNamespace() + ":")) {
            throw new IllegalArgumentException("Eviction pattern must stay within the selected namespace");
        }

        if (request.isDryRun()) {
            log.info("Dry run targeted eviction requested for pattern [{}] by [{}]. Reason: {}",
                    pattern, request.getActorEmail(), request.getReason());
            return true;
        }
        if (!cacheService.isAvailable()) {
            return false;
        }

        invalidationOperations.incrementAndGet();
        try {
            cacheService.deletePattern(pattern);
            log.info("Targeted eviction executed for pattern [{}] by [{}] with reason: {}",
                    pattern, request.getActorEmail(), request.getReason());
            return true;
        } catch (Exception ex) {
            log.error("Failed targeted eviction for pattern [{}]: {}", pattern, ex.getMessage());
            InvalidationFailureTracker tracker = failureTrackerProvider.getIfAvailable();
            if (tracker != null) {
                tracker.recordFailure("TargetedEviction:" + pattern, ex.getMessage());
            }
            return false;
        }
    }

    @Override
    public DistributedCacheMetricsDto getDistributedCacheMetrics() {
        boolean redisAvailable = isRedisAvailable();
        long totalReq = totalRequests.get();
        long hits = cacheHits.get();
        double hitRatio = totalReq > 0 ? (double) hits / totalReq * 100.0 : 0.0;
        int namespaceCount = policyService.getAllPolicies().size();

        long pendingInvals = 0;
        long failedInvals = 0;
        try {
            pendingInvals = invalidationRepository.countByStatus(InvalidationStatus.PENDING);
            failedInvals = invalidationRepository.countByStatus(InvalidationStatus.FAILED);
        } catch (Exception ex) {
            log.trace("Could not read invalidation table counts: {}", ex.getMessage());
        }

        Map<String, Object> details = new HashMap<>();
        details.put("inFlightCoalescedRequests", inFlightLoads.size());
        details.put("staleWritesSuppressed", staleWritesSuppressed.get());

        return DistributedCacheMetricsDto.builder()
                .redisAvailable(redisAvailable)
                .connectionStatus(redisAvailable ? "CONNECTED" : "DEGRADED_LOCAL_FALLBACK")
                .hitRatio(Math.round(hitRatio * 100.0) / 100.0)
                .totalRequests(totalReq)
                .cacheHits(hits)
                .cacheMisses(cacheMisses.get())
                .cacheFallbacks(cacheFallbacks.get())
                .staleWritesSuppressed(staleWritesSuppressed.get())
                .invalidationCount(invalidationOperations.get())
                .pendingInvalidations(pendingInvals)
                .failedInvalidations(failedInvals)
                .registeredNamespacesCount(namespaceCount)
                .additionalDetails(details)
                .build();
    }

    @Override
    public boolean isRedisAvailable() {
        return cacheService.isAvailable();
    }

    private Duration calculateJitteredTtl(DistributedCachePolicyDto policy) {
        long defaultTtl = policy.getDefaultTtlSeconds() != null ? policy.getDefaultTtlSeconds() : 300L;
        long maxTtl = policy.getMaxTtlSeconds() != null ? policy.getMaxTtlSeconds() : 3600L;
        double jitterRatio = policy.getJitterRatio() != null ? policy.getJitterRatio().doubleValue() : 0.15;

        double factor = 1.0 + (ThreadLocalRandom.current().nextDouble(-jitterRatio, jitterRatio));
        long jitteredSeconds = Math.round(defaultTtl * factor);

        long clamped = Math.max(10L, Math.min(jitteredSeconds, maxTtl));
        return Duration.ofSeconds(clamped);
    }

    private void assertKeySecurity(String key) {
        String lower = key.toLowerCase();
        if (lower.contains("password") || lower.contains("secret") || lower.contains("private_key") || lower.contains("token:bearer")) {
            throw new SecurityException("Sensitive credentials or secrets are prohibited from distributed caching: " + key);
        }
    }

    private void recordMetric(String namespace, String outcome) {
        RedisCacheObservabilityMetrics metrics = observabilityMetricsProvider.getIfAvailable();
        if (metrics != null) {
            metrics.recordRequest(namespace, outcome);
        }
    }

    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class VersionedCacheWrapper implements Serializable {
        private Object data;
        private Long version;
        private Long cachedAtEpochMs;
    }
}
