package com.hyrrapp.notification.redis;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.dto.NotificationPreferenceResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Module 37: Domain Cache Service for Notification & Delivery Microservice.
 * Implements cache-aside semantics for:
 *   - User notification preferences (Category A: Disposable Cache, TTL 300s)
 *   - User unread notification counts (Category A: Disposable Cache, TTL 60s)
 *   - Event deduplication tokens (Category B/C: Idempotency Tokens, TTL 24h)
 *
 * Provides circuit-breaking failure tolerance: when Redis is unreachable,
 * gracefully degrades to bounded in-memory LRU or direct authoritative database queries.
 */
@Slf4j
@Service
public class NotificationCacheService {

    private final StringRedisTemplate stringRedisTemplate;
    private final NotificationRedisKeyService keyService;
    private final NotificationRedisProperties properties;
    private final ObjectMapper objectMapper;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> metricsProvider;

    // Observability telemetry counters
    private final AtomicLong cacheHits = new AtomicLong(0);
    private final AtomicLong cacheMisses = new AtomicLong(0);
    private final AtomicLong cacheEvictions = new AtomicLong(0);
    private final AtomicLong cacheErrors = new AtomicLong(0);
    private final AtomicLong lastErrorLogEpochMs = new AtomicLong(0);

    // Bounded in-memory fallback cache (LRU) for testing and degraded operation
    private final Map<String, CacheEntry> localFallbackCache;

    @Autowired
    public NotificationCacheService(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            NotificationRedisKeyService keyService,
            NotificationRedisProperties properties,
            ObjectMapper objectMapper,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> metricsProvider) {
        this.stringRedisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
        this.keyService = keyService != null ? keyService : new NotificationRedisKeyService();
        this.properties = properties != null ? properties : new NotificationRedisProperties();
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.metricsProvider = metricsProvider;

        // 1000 items max with access-order LRU eviction
        this.localFallbackCache = Collections.synchronizedMap(new LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                return size() > 1000;
            }
        });
    }

    private static class CacheEntry {
        final String jsonValue;
        final long expiresAtEpochMs;

        CacheEntry(String jsonValue, long ttlSeconds) {
            this.jsonValue = jsonValue;
            this.expiresAtEpochMs = System.currentTimeMillis() + (ttlSeconds * 1000);
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAtEpochMs;
        }
    }

    // =========================================================================
    // 1. Notification Preferences (Category A: Disposable Cache)
    // =========================================================================

    public Optional<NotificationPreferenceResponse> getCachedPreferences(Long userId, Long tenantId) {
        if (userId == null) return Optional.empty();
        String key = keyService.getPreferenceCacheKey(userId, tenantId);

        String rawJson = getInternal(key);
        if (rawJson == null || rawJson.isBlank()) {
            cacheMisses.incrementAndGet();
            if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                metricsProvider.getIfAvailable().recordCacheMiss("PREFERENCES");
            }
            return Optional.empty();
        }

        try {
            NotificationPreferenceResponse resp = objectMapper.readValue(rawJson, NotificationPreferenceResponse.class);
            cacheHits.incrementAndGet();
            if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                metricsProvider.getIfAvailable().recordCacheHit("PREFERENCES");
            }
            return Optional.ofNullable(resp);
        } catch (Exception ex) {
            log.warn("Failed to deserialize cached preferences for key [{}]: {}", key, ex.getMessage());
            evictInternal(key);
            cacheMisses.incrementAndGet();
            if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                metricsProvider.getIfAvailable().recordCacheMiss("PREFERENCES");
            }
            return Optional.empty();
        }
    }

    public void cachePreferences(Long userId, Long tenantId, NotificationPreferenceResponse preferences) {
        if (userId == null || preferences == null) return;
        String key = keyService.getPreferenceCacheKey(userId, tenantId);
        try {
            String json = objectMapper.writeValueAsString(preferences);
            setInternal(key, json, properties.getPreferenceTtlSeconds());
        } catch (Exception ex) {
            log.warn("Failed to serialize preferences for cache key [{}]: {}", key, ex.getMessage());
        }
    }

    public void evictPreferences(Long userId, Long tenantId) {
        if (userId == null) return;
        String key = keyService.getPreferenceCacheKey(userId, tenantId);
        evictInternal(key);
    }

    // =========================================================================
    // 2. Unread Notification Counts (Category A: Disposable Cache)
    // =========================================================================

    public Optional<Long> getCachedUnreadCount(Long userId, Long tenantId) {
        if (userId == null) return Optional.empty();
        String key = keyService.getUnreadCountCacheKey(userId, tenantId);

        String val = getInternal(key);
        if (val == null || val.isBlank()) {
            cacheMisses.incrementAndGet();
            if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                metricsProvider.getIfAvailable().recordCacheMiss("UNREAD_COUNT");
            }
            return Optional.empty();
        }

        try {
            long count = Long.parseLong(val.trim());
            cacheHits.incrementAndGet();
            if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                metricsProvider.getIfAvailable().recordCacheHit("UNREAD_COUNT");
            }
            return Optional.of(count);
        } catch (NumberFormatException nfe) {
            evictInternal(key);
            cacheMisses.incrementAndGet();
            if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                metricsProvider.getIfAvailable().recordCacheMiss("UNREAD_COUNT");
            }
            return Optional.empty();
        }
    }

    public void cacheUnreadCount(Long userId, Long tenantId, long count) {
        if (userId == null) return;
        String key = keyService.getUnreadCountCacheKey(userId, tenantId);
        setInternal(key, String.valueOf(count), properties.getUnreadCountTtlSeconds());
    }

    public void evictUnreadCount(Long userId, Long tenantId) {
        if (userId == null) return;
        String key = keyService.getUnreadCountCacheKey(userId, tenantId);
        evictInternal(key);
    }

    // =========================================================================
    // 3. Event Deduplication Tokens (Category B/C: Coordination / Idempotency)
    // =========================================================================

    public boolean isEventProcessed(String eventKey) {
        if (eventKey == null || eventKey.isBlank()) return false;
        String key = keyService.getEventDeduplicationKey(eventKey);
        String val = getInternal(key);
        return val != null && !val.isBlank();
    }

    public void markEventProcessed(String eventKey, long ttlSeconds) {
        if (eventKey == null || eventKey.isBlank()) return;
        String key = keyService.getEventDeduplicationKey(eventKey);
        long effectiveTtl = ttlSeconds > 0 ? ttlSeconds : properties.getDedupTtlSeconds();
        setInternal(key, "PROCESSED", effectiveTtl);
    }

    // =========================================================================
    // 3b. Tenant Notification Configuration (Category A: Disposable Cache)
    // =========================================================================

    public Optional<String> getCachedTenantConfigurationJson(Long tenantId) {
        if (tenantId == null) return Optional.empty();
        String key = keyService.getTenantConfigCacheKey(tenantId);
        String rawJson = getInternal(key);
        if (rawJson == null || rawJson.isBlank()) {
            cacheMisses.incrementAndGet();
            if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                metricsProvider.getIfAvailable().recordCacheMiss("TENANT_CONFIG");
            }
            return Optional.empty();
        }
        cacheHits.incrementAndGet();
        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            metricsProvider.getIfAvailable().recordCacheHit("TENANT_CONFIG");
        }
        return Optional.of(rawJson);
    }

    public void cacheTenantConfigurationJson(Long tenantId, String configJson) {
        if (tenantId == null || configJson == null) return;
        String key = keyService.getTenantConfigCacheKey(tenantId);
        long ttl = properties.getPreferenceTtlSeconds() > 0 ? properties.getPreferenceTtlSeconds() : 300L;
        setInternal(key, configJson, ttl);
    }

    public void evictTenantConfiguration(Long tenantId) {
        if (tenantId == null) return;
        String key = keyService.getTenantConfigCacheKey(tenantId);
        evictInternal(key);
    }

    // =========================================================================
    // 4. Invalidation & Batch Evictions
    // =========================================================================

    public void evictAllForUser(Long userId, Long tenantId) {
        if (userId == null) return;
        evictPreferences(userId, tenantId);
        evictUnreadCount(userId, tenantId);
    }

    // =========================================================================
    // 5. Internal Resilience and Cache-Aside primitives
    // =========================================================================

    private String getInternal(String key) {
        if (stringRedisTemplate != null) {
            try {
                return stringRedisTemplate.opsForValue().get(key);
            } catch (Exception ex) {
                recordCacheError(key, "GET", ex);
            }
        }

        // In-memory fallback
        if (properties.isFallbackToMemory()) {
            CacheEntry entry = localFallbackCache.get(key);
            if (entry != null) {
                if (entry.isExpired()) {
                    localFallbackCache.remove(key);
                    return null;
                }
                return entry.jsonValue;
            }
        }
        return null;
    }

    private void setInternal(String key, String value, long ttlSeconds) {
        if (stringRedisTemplate != null) {
            try {
                stringRedisTemplate.opsForValue().set(key, value, Duration.ofSeconds(ttlSeconds));
                return;
            } catch (Exception ex) {
                recordCacheError(key, "SET", ex);
            }
        }

        // In-memory fallback
        if (properties.isFallbackToMemory()) {
            localFallbackCache.put(key, new CacheEntry(value, ttlSeconds));
        }
    }

    private void evictInternal(String key) {
        cacheEvictions.incrementAndGet();
        if (stringRedisTemplate != null) {
            try {
                stringRedisTemplate.delete(key);
            } catch (Exception ex) {
                recordCacheError(key, "DELETE", ex);
            }
        }
        if (properties.isFallbackToMemory()) {
            localFallbackCache.remove(key);
        }
    }

    private void recordCacheError(String key, String op, Exception ex) {
        cacheErrors.incrementAndGet();
        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            metricsProvider.getIfAvailable().recordCacheError(key, op);
        }
        long now = System.currentTimeMillis();
        long last = lastErrorLogEpochMs.get();
        if (now - last > properties.getWarningThrottleIntervalMs() && lastErrorLogEpochMs.compareAndSet(last, now)) {
            log.warn("Redis operation [{}] failed for key [{}]: {}. Engaging safe fallback. (Throttled for {}s)",
                    op, key, ex.getMessage(), properties.getWarningThrottleIntervalMs() / 1000);
        }
    }

    // =========================================================================
    // 6. Observability Telemetry Snapshot
    // =========================================================================

    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();
        long hits = cacheHits.get();
        long misses = cacheMisses.get();
        long total = hits + misses;
        double hitRatio = total > 0 ? (double) hits / total : 0.0;

        stats.put("hits", hits);
        stats.put("misses", misses);
        stats.put("evictions", cacheEvictions.get());
        stats.put("errors", cacheErrors.get());
        stats.put("hitRatio", Math.round(hitRatio * 10000.0) / 100.0);
        stats.put("redisConfigured", stringRedisTemplate != null);
        stats.put("localFallbackEntries", localFallbackCache.size());
        stats.put("preferenceTtlSeconds", properties.getPreferenceTtlSeconds());
        stats.put("unreadCountTtlSeconds", properties.getUnreadCountTtlSeconds());
        return stats;
    }
}
