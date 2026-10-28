package com.hyrrapp.config;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enterprise Redis Rate Limiter with production-hardened Bounded In-Memory Fallback (Module 28).
 * Guarantees zero fail-open security bypass during Redis degradation or network partitions.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisRateLimitService implements RateLimitService {

    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;

    public static final int MAX_FALLBACK_BUCKETS = 20_000;
    private final ConcurrentHashMap<String, FallbackBucket> fallbackBuckets = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "redis-ratelimit-fallback-cleaner");
        t.setDaemon(true);
        return t;
    });

    private final AtomicLong lastThrottledWarnEpochMs = new AtomicLong(0);
    private volatile long lastRedisFailureEpochMs = 0;

    static class FallbackBucket {
        final AtomicInteger count = new AtomicInteger(0);
        volatile long windowStartSecond = Instant.now().getEpochSecond();
        volatile long lastAccessedEpochSecond = Instant.now().getEpochSecond();

        boolean tryConsume(int maxPerMinute) {
            return checkLimit(maxPerMinute).allowed();
        }

        RateLimitResult checkLimit(int maxPerMinute) {
            long currentSecond = Instant.now().getEpochSecond();
            this.lastAccessedEpochSecond = currentSecond;
            if (currentSecond - windowStartSecond >= 60) {
                synchronized (this) {
                    if (currentSecond - windowStartSecond >= 60) {
                        count.set(0);
                        windowStartSecond = currentSecond;
                    }
                }
            }
            int current = count.incrementAndGet();
            long elapsed = currentSecond - windowStartSecond;
            long reset = Math.max(1, 60 - elapsed);
            boolean allowed = current <= maxPerMinute;
            long remaining = Math.max(0, maxPerMinute - current);
            return new RateLimitResult(allowed, maxPerMinute, remaining, reset);
        }

        boolean isStale(long currentSecond) {
            return (currentSecond - lastAccessedEpochSecond) > 120L;
        }
    }

    {
        // Periodic eviction every 60s to prevent memory accumulation in fallback map
        cleanupExecutor.scheduleAtFixedRate(this::evictStaleFallbackBuckets, 60, 60, TimeUnit.SECONDS);
    }

    @Override
    public boolean tryConsume(String rateType, String clientIp, int maxAllowedPerMinute) {
        return checkLimit(rateType, clientIp, maxAllowedPerMinute).allowed();
    }

    @Override
    public RateLimitResult checkLimit(String rateType, String clientIp, int maxAllowedPerMinute) {
        String redisRateKey = redisKeyService.getRateLimitKey(rateType, clientIp);

        try {
            Long currentCount = cacheService.increment(redisRateKey, 1, 60);
            if (currentCount != null) {
                boolean allowed = currentCount <= maxAllowedPerMinute;
                long remaining = Math.max(0, maxAllowedPerMinute - currentCount);
                return new RateLimitResult(allowed, maxAllowedPerMinute, remaining, 60);
            }
        } catch (Exception ex) {
            // Redis error handled below
        }

        // Redis is unavailable or failed -> Fallback to bounded local in-memory rate limiting
        lastRedisFailureEpochMs = System.currentTimeMillis();
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastThrottledWarnEpochMs.get() > 30_000) {
            if (lastThrottledWarnEpochMs.compareAndSet(lastThrottledWarnEpochMs.get(), nowMs)) {
                log.warn("Redis unavailable for rate limiting key [{}:{}]. Activated local bounded fallback limiter.", rateType, clientIp);
            }
        }

        return checkFallbackLimit(redisRateKey, maxAllowedPerMinute);
    }

    private RateLimitResult checkFallbackLimit(String key, int maxPerMinute) {
        if (fallbackBuckets.size() >= MAX_FALLBACK_BUCKETS && !fallbackBuckets.containsKey(key)) {
            evictStaleFallbackBuckets();
            if (fallbackBuckets.size() >= MAX_FALLBACK_BUCKETS) {
                // If capacity is reached, deny to prevent heap exhaustion under DDoS
                log.warn("Rate limit fallback capacity exhausted ({} buckets). Rejecting request safely.", MAX_FALLBACK_BUCKETS);
                return new RateLimitResult(false, maxPerMinute, 0, 60);
            }
        }

        FallbackBucket bucket = fallbackBuckets.computeIfAbsent(key, k -> new FallbackBucket());
        return bucket.checkLimit(maxPerMinute);
    }

    private void evictStaleFallbackBuckets() {
        long currentSecond = Instant.now().getEpochSecond();
        for (Map.Entry<String, FallbackBucket> entry : fallbackBuckets.entrySet()) {
            if (entry.getValue().isStale(currentSecond)) {
                fallbackBuckets.remove(entry.getKey());
            }
        }
    }

    @Override
    public boolean isDegraded() {
        return (System.currentTimeMillis() - lastRedisFailureEpochMs) < 60_000;
    }

    @PreDestroy
    public void shutdown() {
        cleanupExecutor.shutdownNow();
    }
}
