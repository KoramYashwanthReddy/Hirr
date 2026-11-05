package com.hyrrapp.search.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Production implementation of {@link SearchCacheService} providing dual-tier (L1 + L2) caching (Module 43).
 *
 * <p>Key architectural properties:
 * <ul>
 *   <li><b>L1 In-Memory Tier:</b> Ultra-fast concurrent bounded cache with microsecond latency.</li>
 *   <li><b>L2 Distributed Tier:</b> Redis via {@link StringRedisTemplate} with bounded timeouts.</li>
 *   <li><b>Fail-Safe Degradation:</b> If Redis is offline, slow, or throwing errors, gracefully falls back to L1 or primary execution without authorization bypass or application crash.</li>
 *   <li><b>Post-Deserialization Tenant Validation:</b> Validates that cached payload matches the caller's verified tenant and authorization tier before returning.</li>
 *   <li><b>Deterministic Invalidation:</b> Targets tenant and domain scopes accurately without affecting unrelated tenants.</li>
 * </ul>
 */
@Slf4j
@Service
public class DualTierSearchCacheManager implements SearchCacheService {

    private final SearchCacheProperties properties;
    private final SearchAuthorizationService authorizationService;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> operationMetricsProvider;
    private final SearchCacheMetrics metrics = new SearchCacheMetrics();

    private final Map<String, L1Entry> l1Cache = new ConcurrentHashMap<>();

    private record L1Entry(
            String key,
            String jsonEnvelope,
            long expiresAtEpochMs,
            Long tenantId,
            String authTier
    ) {}

    public DualTierSearchCacheManager(
            SearchCacheProperties properties,
            SearchAuthorizationService authorizationService,
            ObjectMapper objectMapper,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this(properties, authorizationService, objectMapper, redisTemplateProvider, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DualTierSearchCacheManager(
            SearchCacheProperties properties,
            SearchAuthorizationService authorizationService,
            ObjectMapper objectMapper,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectProvider<com.hyrrapp.search.observability.SearchOperationMetrics> operationMetricsProvider) {
        this.properties = properties != null ? properties : new SearchCacheProperties();
        this.authorizationService = authorizationService;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.redisTemplateProvider = redisTemplateProvider;
        this.operationMetricsProvider = operationMetricsProvider;
    }

    private void recordOperationMetric(String tier, String op, String outcome) {
        if (operationMetricsProvider != null && operationMetricsProvider.getIfAvailable() != null) {
            operationMetricsProvider.getIfAvailable().recordCacheOperation(tier, op, outcome);
        }
    }

    @Override
    public <T> Optional<T> get(
            String key,
            Class<T> targetClass,
            SearchPrincipal principal,
            Long expectedTenantId,
            String expectedAuthTier) {

        if (!properties.isEnabled() || key == null || key.isBlank()) {
            return Optional.empty();
        }

        // 1. Try Tier 1: L1 In-Memory Cache
        L1Entry l1Entry = l1Cache.get(key);
        if (l1Entry != null) {
            if (System.currentTimeMillis() > l1Entry.expiresAtEpochMs()) {
                l1Cache.remove(key);
            } else {
                Optional<T> validated = deserializeAndValidate(
                        l1Entry.jsonEnvelope(), targetClass, principal, expectedTenantId, expectedAuthTier
                );
                if (validated.isPresent()) {
                    metrics.recordHit(true);
                    recordOperationMetric("l1", "get", "hit");
                    return validated;
                }
            }
        }

        // 2. Try Tier 2: L2 Distributed Redis Cache (if enabled & connected)
        StringRedisTemplate redisTemplate = getRedisTemplateIfOperational();
        if (redisTemplate != null) {
            try {
                String json = redisTemplate.opsForValue().get(key);
                if (json != null && !json.isBlank()) {
                    Optional<T> validated = deserializeAndValidate(
                            json, targetClass, principal, expectedTenantId, expectedAuthTier
                    );
                    if (validated.isPresent()) {
                        metrics.recordHit(false);
                        recordOperationMetric("l2", "get", "hit");
                        // Populate back into L1
                        populateL1(key, json, resolveRemainingTtlMs(key, redisTemplate), expectedTenantId, expectedAuthTier);
                        return validated;
                    }
                }
            } catch (Exception ex) {
                metrics.recordL2Fallback();
                recordOperationMetric("l2", "get", "fallback");
                log.warn("Redis L2 cache read failed for key='{}': {}. Falling back safely.", key, ex.getMessage());
            }
        }

        metrics.recordMiss();
        recordOperationMetric("l2", "get", "miss");
        return Optional.empty();
    }

    @Override
    public <T> Optional<T> get(
            String key,
            Class<T> targetClass,
            Long expectedTenantId,
            String expectedAuthTier) {
        return get(key, targetClass, null, expectedTenantId, expectedAuthTier);
    }

    @Override
    public <T> void put(String key, T value, long ttlSeconds, Long tenantId, String authTier) {
        if (!properties.isEnabled() || key == null || key.isBlank() || value == null) {
            return;
        }

        long effectiveTtlSeconds = ttlSeconds > 0 ? ttlSeconds : properties.getDefaultTtlSeconds();
        long now = System.currentTimeMillis();

        SearchCacheEnvelope<T> envelope = SearchCacheEnvelope.<T>builder()
                .schemaVersion(1)
                .cacheKey(key)
                .authTier(authTier != null ? authTier : "PUBLIC")
                .tenantId(tenantId)
                .cachedAtEpochMs(now)
                .ttlSeconds(effectiveTtlSeconds)
                .payload(value)
                .build();

        String json;
        try {
            json = objectMapper.writeValueAsString(envelope);
        } catch (Exception ex) {
            metrics.recordSerializationError();
            log.warn("Failed to serialize cache envelope for key='{}': {}", key, ex.getMessage());
            return;
        }

        long ttlMs = effectiveTtlSeconds * 1000L;

        // 1. Write to L1 in-memory
        populateL1(key, json, ttlMs, tenantId, authTier);

        // 2. Write to L2 Redis (if enabled & connected)
        StringRedisTemplate redisTemplate = getRedisTemplateIfOperational();
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(key, json, Duration.ofSeconds(effectiveTtlSeconds));
            } catch (Exception ex) {
                metrics.recordL2Fallback();
                log.warn("Redis L2 cache write failed for key='{}': {}. Continuing with L1.", key, ex.getMessage());
            }
        }

        metrics.recordPut();
        recordOperationMetric("both", "put", "success");
    }

    @Override
    public void evict(String key) {
        if (key == null || key.isBlank()) {
            return;
        }

        l1Cache.remove(key);

        StringRedisTemplate redisTemplate = getRedisTemplateIfOperational();
        if (redisTemplate != null) {
            try {
                redisTemplate.delete(key);
            } catch (Exception ex) {
                metrics.recordL2Fallback();
                recordOperationMetric("l2", "evict", "fallback");
                log.warn("Redis L2 eviction failed for key='{}': {}", key, ex.getMessage());
            }
        }

        metrics.recordEviction(1);
        recordOperationMetric("both", "evict", "success");
    }

    @Override
    public void evictByDomain(SearchEntityType domain, Long tenantId) {
        if (domain != null) {
            evictByDomain(domain.getCode(), tenantId);
        }
    }

    @Override
    public void evictByDomain(String domain, Long tenantId) {
        if (domain == null || domain.isBlank()) {
            return;
        }

        String domainCode = domain.trim().toLowerCase(Locale.ROOT);
        String tenantToken = (tenantId != null && tenantId > 0) ? "t" + tenantId : "";

        // Evict from L1
        long evictedCount = 0;
        Iterator<Map.Entry<String, L1Entry>> iterator = l1Cache.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, L1Entry> entry = iterator.next();
            String k = entry.getKey();
            boolean domainMatch = k.contains(":" + domainCode + ":") || k.contains(":" + domainCode) || k.contains(":all:");
            boolean tenantMatch = tenantToken.isEmpty() || k.contains(":" + tenantToken + ":");
            if (domainMatch && tenantMatch) {
                iterator.remove();
                evictedCount++;
            }
        }

        // Evict from L2 Redis
        StringRedisTemplate redisTemplate = getRedisTemplateIfOperational();
        if (redisTemplate != null) {
            try {
                String pattern = properties.getKeyPrefix() + "*" + (tenantToken.isEmpty() ? "" : tenantToken + "*") + domainCode + "*";
                Set<String> keys = redisTemplate.keys(pattern);
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                    evictedCount += keys.size();
                }
            } catch (Exception ex) {
                metrics.recordL2Fallback();
                log.warn("Redis L2 domain eviction failed for domain='{}': {}", domainCode, ex.getMessage());
            }
        }

        metrics.recordEviction(evictedCount);
        log.info("Evicted {} cache entries for domain='{}' tenantId={}", evictedCount, domainCode, tenantId);
    }

    @Override
    public void evictByTenant(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            return;
        }

        String tenantToken = "t" + tenantId;
        long evictedCount = 0;

        // Evict from L1
        Iterator<Map.Entry<String, L1Entry>> iterator = l1Cache.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, L1Entry> entry = iterator.next();
            L1Entry val = entry.getValue();
            if (tenantId.equals(val.tenantId()) || entry.getKey().contains(":" + tenantToken + ":")) {
                iterator.remove();
                evictedCount++;
            }
        }

        // Evict from L2 Redis
        StringRedisTemplate redisTemplate = getRedisTemplateIfOperational();
        if (redisTemplate != null) {
            try {
                String pattern = properties.getKeyPrefix() + "*:" + tenantToken + ":*";
                Set<String> keys = redisTemplate.keys(pattern);
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                    evictedCount += keys.size();
                }
            } catch (Exception ex) {
                metrics.recordL2Fallback();
                log.warn("Redis L2 tenant eviction failed for tenantId={}: {}", tenantId, ex.getMessage());
            }
        }

        metrics.recordEviction(evictedCount);
        log.info("Evicted {} cache entries for tenantId={}", evictedCount, tenantId);
    }

    @Override
    public void clearAll() {
        long count = l1Cache.size();
        l1Cache.clear();

        StringRedisTemplate redisTemplate = getRedisTemplateIfOperational();
        if (redisTemplate != null) {
            try {
                Set<String> keys = redisTemplate.keys(properties.getKeyPrefix() + "*");
                if (keys != null && !keys.isEmpty()) {
                    count += keys.size();
                    redisTemplate.delete(keys);
                }
            } catch (Exception ex) {
                metrics.recordL2Fallback();
                log.warn("Redis L2 clearAll failed: {}", ex.getMessage());
            }
        }

        metrics.recordEviction(count);
        log.info("Cleared all search cache entries (count={})", count);
    }

    @Override
    public SearchCacheMetrics getMetrics() {
        return metrics;
    }

    @Override
    public boolean isRedisConnected() {
        StringRedisTemplate template = getRedisTemplateIfOperational();
        if (template == null) {
            return false;
        }
        try {
            String pong = template.getConnectionFactory() != null
                    ? template.getConnectionFactory().getConnection().ping()
                    : null;
            return "PONG".equalsIgnoreCase(pong);
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public long getL1Size() {
        return l1Cache.size();
    }

    private <T> Optional<T> deserializeAndValidate(
            String json,
            Class<T> targetClass,
            SearchPrincipal principal,
            Long expectedTenantId,
            String expectedAuthTier) {

        try {
            JavaType envelopeType = objectMapper.getTypeFactory()
                    .constructParametricType(SearchCacheEnvelope.class, targetClass);
            SearchCacheEnvelope<T> envelope = objectMapper.readValue(json, envelopeType);

            if (envelope == null || envelope.getPayload() == null) {
                return Optional.empty();
            }

            if (envelope.isExpired()) {
                return Optional.empty();
            }

            // Post-deserialization Tenant Boundary Verification
            boolean isPlatformAdmin = authorizationService != null && authorizationService.isPlatformAdmin(principal);
            if (!isPlatformAdmin && envelope.getTenantId() != null) {
                if (expectedTenantId == null || !expectedTenantId.equals(envelope.getTenantId())) {
                    log.warn("Security boundary violation detected in cache read: expectedTenant={} but cachedTenant={}. Rejecting cache hit.",
                            expectedTenantId, envelope.getTenantId());
                    return Optional.empty();
                }
            }

            // Post-deserialization Authorization Tier Verification
            if (!isPlatformAdmin) {
                String cachedAuthTier = envelope.getAuthTier();
                if ("RECRUITER".equals(cachedAuthTier) || "ADMIN".equals(cachedAuthTier)) {
                    if (expectedAuthTier == null || (!"RECRUITER".equals(expectedAuthTier) && !"ADMIN".equals(expectedAuthTier))) {
                        log.warn("Privilege escalation detected in cache read: cachedAuthTier={} but callerAuthTier={}. Rejecting cache hit.",
                                cachedAuthTier, expectedAuthTier);
                        return Optional.empty();
                    }
                }
            }

            return Optional.of(envelope.getPayload());
        } catch (Exception ex) {
            metrics.recordSerializationError();
            log.warn("Failed to deserialize search cache envelope: {}. Treating as miss.", ex.getMessage());
            return Optional.empty();
        }
    }

    private void populateL1(String key, String json, long ttlMs, Long tenantId, String authTier) {
        if (l1Cache.size() >= properties.getMaxL1Entries()) {
            evictExpiredOrOldestL1Entries();
        }
        long expiresAt = System.currentTimeMillis() + (ttlMs > 0 ? ttlMs : (properties.getDefaultTtlSeconds() * 1000L));
        l1Cache.put(key, new L1Entry(key, json, expiresAt, tenantId, authTier));
    }

    private void evictExpiredOrOldestL1Entries() {
        long now = System.currentTimeMillis();
        boolean removedAny = l1Cache.entrySet().removeIf(e -> e.getValue().expiresAtEpochMs() <= now);
        if (!removedAny && !l1Cache.isEmpty()) {
            // Evict roughly 10% of entries if none expired to relieve pressure
            int toRemove = Math.max(1, l1Cache.size() / 10);
            Iterator<String> keyIterator = l1Cache.keySet().iterator();
            while (keyIterator.hasNext() && toRemove > 0) {
                keyIterator.next();
                keyIterator.remove();
                toRemove--;
            }
        }
    }

    private long resolveRemainingTtlMs(String key, StringRedisTemplate redisTemplate) {
        try {
            Long ttlSeconds = redisTemplate.getExpire(key);
            if (ttlSeconds != null && ttlSeconds > 0) {
                return ttlSeconds * 1000L;
            }
        } catch (Exception ignored) {}
        return properties.getDefaultTtlSeconds() * 1000L;
    }

    private StringRedisTemplate getRedisTemplateIfOperational() {
        if (!properties.isRedisEnabled() || redisTemplateProvider == null) {
            return null;
        }
        try {
            return redisTemplateProvider.getIfAvailable();
        } catch (Exception ex) {
            return null;
        }
    }
}
