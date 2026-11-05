package com.hyrrapp.notification.enforcement;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * Module 28: Enterprise Notification Rate Limiter.
 * Evaluates request frequency across user, tenant, and endpoint scopes.
 * Implements atomic distributed rate limiting via Redis Lua scripts with
 * resilient bounded local fallback when Redis is unconfigured or degraded.
 */
@Slf4j
@Service
public class NotificationRateLimiter {

    private static final String ATOMIC_RATE_LIMIT_LUA =
            "local key = KEYS[1]\n" +
            "local limit = tonumber(ARGV[1])\n" +
            "local window = tonumber(ARGV[2])\n" +
            "local cost = tonumber(ARGV[3]) or 1\n" +
            "\n" +
            "local current = redis.call('INCRBY', key, cost)\n" +
            "if current == cost then\n" +
            "    redis.call('EXPIRE', key, window)\n" +
            "else\n" +
            "    local ttl = redis.call('TTL', key)\n" +
            "    if ttl == -1 then\n" +
            "        redis.call('EXPIRE', key, window)\n" +
            "    end\n" +
            "end\n" +
            "\n" +
            "local remaining = limit - current\n" +
            "local allowed = current <= limit\n" +
            "local ttl = redis.call('TTL', key)\n" +
            "if ttl < 0 then ttl = window end\n" +
            "\n" +
            "return { allowed and 1 or 0, remaining >= 0 and remaining or 0, ttl }";

    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> RATE_LIMIT_SCRIPT = new DefaultRedisScript<>(ATOMIC_RATE_LIMIT_LUA, List.class);

    private final StringRedisTemplate redisTemplate;
    private final BoundedNotificationLocalRateLimiter localFallback;
    private final NotificationRateLimitProperties properties;
    private final java.util.concurrent.atomic.AtomicLong lastWarnEpochMs = new java.util.concurrent.atomic.AtomicLong(0);

    @Autowired
    public NotificationRateLimiter(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            BoundedNotificationLocalRateLimiter localFallback,
            NotificationRateLimitProperties properties
    ) {
        this.redisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
        this.localFallback = localFallback != null ? localFallback : new BoundedNotificationLocalRateLimiter();
        this.properties = properties != null ? properties : new NotificationRateLimitProperties();
    }

    public NotificationRateLimitResult evaluateTenantRateLimit(Long tenantId, String featureKey, String tier) {
        if (!properties.isEnabled() || tenantId == null) {
            return NotificationRateLimitResult.allowed("disabled", 10000, 10000, 60, false, "disabled");
        }
        String key = "ratelimit:tenant:" + tenantId + ":" + (featureKey != null ? featureKey : "default");
        return evaluate(key, tier);
    }

    public NotificationRateLimitResult evaluateUserRateLimit(Long userId, String tier) {
        if (!properties.isEnabled() || userId == null) {
            return NotificationRateLimitResult.allowed("disabled", 10000, 10000, 60, false, "disabled");
        }
        String key = "ratelimit:user:" + userId;
        return evaluate(key, tier);
    }

    public NotificationRateLimitResult evaluateEndpointRateLimit(String endpoint, String tier) {
        if (!properties.isEnabled() || endpoint == null) {
            return NotificationRateLimitResult.allowed("disabled", 10000, 10000, 60, false, "disabled");
        }
        String key = "ratelimit:endpoint:" + endpoint.replace('/', '_');
        return evaluate(key, tier);
    }

    @SuppressWarnings("unchecked")
    public NotificationRateLimitResult evaluate(String key, String tier) {
        NotificationRateLimitProperties.TierConfig tierConfig = properties.getTierConfig(tier);
        int limit = tierConfig.getLimit();
        int windowSeconds = tierConfig.getWindowSeconds();

        if (redisTemplate != null) {
            try {
                List<Long> result = redisTemplate.execute(
                        RATE_LIMIT_SCRIPT,
                        Collections.singletonList(key),
                        String.valueOf(limit),
                        String.valueOf(windowSeconds),
                        "1"
                );

                if (result != null && result.size() >= 3) {
                    boolean allowed = (result.get(0) != null && result.get(0) == 1L);
                    long remaining = result.get(1) != null ? result.get(1) : 0L;
                    long resetSeconds = result.get(2) != null ? result.get(2) : windowSeconds;

                    if (allowed) {
                        return NotificationRateLimitResult.allowed(tier, limit, remaining, resetSeconds, false, key);
                    } else {
                        return NotificationRateLimitResult.rejected(tier, limit, resetSeconds, false, key);
                    }
                }
            } catch (Exception ex) {
                long now = System.currentTimeMillis();
                long last = lastWarnEpochMs.get();
                if (now - last > 30_000 && lastWarnEpochMs.compareAndSet(last, now)) {
                    log.warn("Redis rate-limiting error for key [{}]: {}. Engaging local fallback limiter. (Further warnings throttled for 30s)",
                            key, ex.getMessage());
                }
            }
        }

        // Bounded local fallback
        return localFallback.tryConsume(key, tier, limit, windowSeconds);
    }
}

