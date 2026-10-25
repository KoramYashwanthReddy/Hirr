package com.hyrrapp.gateway.ratelimit;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enterprise implementation of distributed atomic rate limiting using Redis Lua scripts
 * with automatic bounded local fallback under Redis partition or degradation.
 */
@Slf4j
@Component
public class DefaultRedisRateLimitOperations implements RedisRateLimitOperations {

    /**
     * Atomic sliding/fixed window Lua script.
     * Evaluates INCRBY, ensures TTL persistence, and returns:
     * - result[1]: 1 if allowed, 0 if rate-limited
     * - result[2]: remaining requests in window
     * - result[3]: seconds until window reset
     */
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

    private final StringRedisTemplate stringRedisTemplate;
    private final BoundedLocalRateLimiter localFallbackLimiter;
    private final GatewayRateLimitProperties properties;
    private final MeterRegistry meterRegistry;

    private final AtomicLong lastThrottledWarnEpochMs = new AtomicLong(0);
    private volatile long lastRedisFailureEpochMs = 0;

    public DefaultRedisRateLimitOperations(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            BoundedLocalRateLimiter localFallbackLimiter,
            GatewayRateLimitProperties properties) {
        this(redisTemplateProvider, localFallbackLimiter, properties, null);
    }

    @Autowired
    public DefaultRedisRateLimitOperations(
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            BoundedLocalRateLimiter localFallbackLimiter,
            GatewayRateLimitProperties properties,
            @Autowired(required = false) MeterRegistry meterRegistry) {
        this.stringRedisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
        this.localFallbackLimiter = localFallbackLimiter != null ? localFallbackLimiter : new BoundedLocalRateLimiter();
        this.properties = properties != null ? properties : new GatewayRateLimitProperties();
        this.meterRegistry = meterRegistry;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RateLimitResult tryConsume(String key, String tier, int limit, int windowSeconds, boolean failClosed) {
        if (stringRedisTemplate != null) {
            try {
                long startNanos = System.nanoTime();
                List<Long> result = stringRedisTemplate.execute(
                        RATE_LIMIT_SCRIPT,
                        Collections.singletonList(key),
                        String.valueOf(limit),
                        String.valueOf(windowSeconds),
                        "1"
                );

                if (meterRegistry != null) {
                    meterRegistry.timer("hyrrapp.gateway.ratelimit.evaluation.duration").record(System.nanoTime() - startNanos, java.util.concurrent.TimeUnit.NANOSECONDS);
                }

                if (result != null && result.size() >= 3) {
                    boolean allowed = (result.get(0) != null && result.get(0) == 1L);
                    long remaining = result.get(1) != null ? result.get(1) : 0L;
                    long resetSeconds = result.get(2) != null ? result.get(2) : windowSeconds;

                    if (allowed) {
                        return RateLimitResult.allowed(tier, limit, remaining, resetSeconds, false, key);
                    } else {
                        return RateLimitResult.rejected(tier, limit, resetSeconds, false, key);
                    }
                }
            } catch (Exception ex) {
                recordRedisError(ex, key);
            }
        }

        // Redis is unavailable, unconfigured, or timed out -> Activate degraded mode
        return handleDegradedMode(key, tier, limit, windowSeconds, failClosed);
    }

    private RateLimitResult handleDegradedMode(String key, String tier, int limit, int windowSeconds, boolean failClosed) {
        lastRedisFailureEpochMs = System.currentTimeMillis();

        if (meterRegistry != null) {
            meterRegistry.counter("hyrrapp.gateway.ratelimit.degraded.total", "tier", tier).increment();
        }

        // If tier is sensitive and configured to fail-closed without Redis
        if (failClosed && properties.isFailClosedOnSensitive()) {
            log.warn("DEGRADED MODE FAIL-CLOSED: Redis unavailable for sensitive tier '{}' key [{}]. Rejecting request.", tier, key);
            return RateLimitResult.rejected(tier, limit, windowSeconds, true, key);
        }

        // Otherwise use bounded local in-memory fallback
        return localFallbackLimiter.tryConsume(key, tier, limit, windowSeconds);
    }

    private void recordRedisError(Exception ex, String key) {
        lastRedisFailureEpochMs = System.currentTimeMillis();
        long now = System.currentTimeMillis();
        if (now - lastThrottledWarnEpochMs.get() > 30_000L) {
            if (lastThrottledWarnEpochMs.compareAndSet(lastThrottledWarnEpochMs.get(), now)) {
                log.warn("Redis edge rate limiting operation failed for key [{}]: {}. Operating in degraded mode.",
                        key, ex.getMessage());
            }
        }
        if (meterRegistry != null) {
            meterRegistry.counter("hyrrapp.gateway.ratelimit.redis.errors").increment();
        }
    }

    @Override
    public boolean isRedisAvailable() {
        if (stringRedisTemplate == null) {
            return false;
        }
        try {
            if (stringRedisTemplate.getConnectionFactory() == null) {
                return false;
            }
            String ping = stringRedisTemplate.getConnectionFactory().getConnection().ping();
            return "PONG".equalsIgnoreCase(ping);
        } catch (Exception ex) {
            return false;
        }
    }

    public boolean isDegraded() {
        return (System.currentTimeMillis() - lastRedisFailureEpochMs) < 60_000L;
    }
}
