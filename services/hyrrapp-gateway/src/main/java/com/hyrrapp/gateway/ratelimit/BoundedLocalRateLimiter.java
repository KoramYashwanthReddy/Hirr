package com.hyrrapp.gateway.ratelimit;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Bounded local in-memory rate limiter utilized during Redis degradation or local testing.
 * Strictly caps active buckets at 10,000 with automatic background eviction to prevent heap exhaustion.
 */
@Slf4j
@Component
public class BoundedLocalRateLimiter {

    public static final int DEFAULT_MAX_BUCKETS = 10_000;

    static class LocalBucket {
        final AtomicInteger count = new AtomicInteger(0);
        volatile long windowStartSecond = Instant.now().getEpochSecond();
        volatile long lastAccessedEpochSecond = Instant.now().getEpochSecond();

        RateLimitResult consume(String tier, int limit, int windowSeconds, String key) {
            long currentSecond = Instant.now().getEpochSecond();
            this.lastAccessedEpochSecond = currentSecond;

            long elapsed = currentSecond - windowStartSecond;
            if (elapsed >= windowSeconds) {
                synchronized (this) {
                    if (currentSecond - windowStartSecond >= windowSeconds) {
                        count.set(0);
                        windowStartSecond = currentSecond;
                    }
                }
            }

            int current = count.incrementAndGet();
            long resetSeconds = Math.max(1, windowSeconds - (currentSecond - windowStartSecond));

            if (current <= limit) {
                return RateLimitResult.allowed(tier, limit, limit - current, resetSeconds, true, key);
            } else {
                return RateLimitResult.rejected(tier, limit, resetSeconds, true, key);
            }
        }

        boolean isStale(long currentSecond, int windowSeconds) {
            return (currentSecond - lastAccessedEpochSecond) > (windowSeconds * 2L);
        }
    }

    private final ConcurrentHashMap<String, LocalBucket> buckets = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupExecutor;
    private final int maxBuckets;

    public BoundedLocalRateLimiter() {
        this(DEFAULT_MAX_BUCKETS);
    }

    public BoundedLocalRateLimiter(int maxBuckets) {
        this.maxBuckets = maxBuckets > 0 ? maxBuckets : DEFAULT_MAX_BUCKETS;
        this.cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "gateway-local-ratelimit-cleaner");
            t.setDaemon(true);
            return t;
        });
        this.cleanupExecutor.scheduleAtFixedRate(this::evictStaleBuckets, 30, 30, TimeUnit.SECONDS);
    }

    public RateLimitResult tryConsume(String key, String tier, int limit, int windowSeconds) {
        if (buckets.size() >= maxBuckets && !buckets.containsKey(key)) {
            evictStaleBuckets();
            if (buckets.size() >= maxBuckets) {
                log.warn("Local rate limit fallback capacity exhausted ({} buckets). Rejecting request safely.", maxBuckets);
                return RateLimitResult.rejected(tier, limit, windowSeconds, true, key);
            }
        }

        LocalBucket bucket = buckets.computeIfAbsent(key, k -> new LocalBucket());
        return bucket.consume(tier, limit, windowSeconds, key);
    }

    public void evictStaleBuckets() {
        long currentSecond = Instant.now().getEpochSecond();
        int initialSize = buckets.size();
        for (Map.Entry<String, LocalBucket> entry : buckets.entrySet()) {
            if (entry.getValue().isStale(currentSecond, 60)) {
                buckets.remove(entry.getKey());
            }
        }
        int removed = initialSize - buckets.size();
        if (removed > 0) {
            log.debug("Evicted {} stale local rate limit buckets. Remaining: {}", removed, buckets.size());
        }
    }

    public int getActiveBucketCount() {
        return buckets.size();
    }

    public void clear() {
        buckets.clear();
    }

    @PreDestroy
    public void shutdown() {
        cleanupExecutor.shutdownNow();
    }
}
