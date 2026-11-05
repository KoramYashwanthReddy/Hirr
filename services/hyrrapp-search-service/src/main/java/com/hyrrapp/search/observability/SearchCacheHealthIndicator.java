package com.hyrrapp.search.observability;

import com.hyrrapp.search.cache.SearchCacheProperties;
import com.hyrrapp.search.cache.SearchCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Health indicator for HUSP search cache tier (Module 45).
 * <p>
 * Verifies L1 in-memory status and probes L2 Redis connectivity when enabled.
 * Adheres to the operational contract that cache degradation gracefully falls back to L1,
 * without crashing or marking the entire application unavailable.
 */
@Slf4j
@Component("searchCacheHealthIndicator")
@RequiredArgsConstructor
public class SearchCacheHealthIndicator implements HealthIndicator {

    private final SearchCacheProperties properties;
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectProvider<SearchCacheService> cacheServiceProvider;

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();
        details.put("cacheEnabled", properties.isEnabled());
        details.put("redisEnabled", properties.isRedisEnabled());
        details.put("maxL1Entries", properties.getMaxL1Entries());

        SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null) {
            details.put("l1Size", cacheService.getL1Size());
            details.put("hitRate", cacheService.getMetrics().getHitRate());
        }

        if (!properties.isEnabled()) {
            details.put("status", "DISABLED");
            details.put("message", "Search caching is disabled by configuration");
            return Health.up().withDetails(details).build();
        }

        if (!properties.isRedisEnabled()) {
            details.put("status", "ACTIVE_L1_ONLY");
            details.put("tier", "L1_IN_MEMORY");
            details.put("message", "Operating in high-speed local L1 in-memory cache mode");
            return Health.up().withDetails(details).build();
        }

        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (template == null || template.getConnectionFactory() == null) {
            details.put("status", "DEGRADED");
            details.put("tier", "L1_LOCAL_FALLBACK");
            details.put("redisState", "UNAVAILABLE");
            details.put("message", "Redis bean unconfigured; search is protected by local L1 fallback");
            return Health.up().withDetails(details).build();
        }

        try (RedisConnection connection = template.getConnectionFactory().getConnection()) {
            String pingResult = connection.ping();
            if ("PONG".equalsIgnoreCase(pingResult)) {
                details.put("status", "CONNECTED");
                details.put("tier", "DUAL_TIER_L1_L2");
                details.put("redisState", "HEALTHY");
                return Health.up().withDetails(details).build();
            } else {
                details.put("status", "DEGRADED");
                details.put("tier", "L1_LOCAL_FALLBACK");
                details.put("redisState", "UNRESPONSIVE");
                return Health.up().withDetails(details).build();
            }
        } catch (Exception ex) {
            log.warn("Redis health check connection probe failed: {}", ex.getMessage());
            details.put("status", "DEGRADED");
            details.put("tier", "L1_LOCAL_FALLBACK");
            details.put("redisState", "UNREACHABLE");
            details.put("error", "Redis probe failed; operating on local L1 cache");
            return Health.up().withDetails(details).build();
        }
    }
}

