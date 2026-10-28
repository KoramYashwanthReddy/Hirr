package com.hyrrapp.config;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Production-hardened In-Memory Rate Limit Service fallback when Redis is disabled.
 * Enforces a strict upper bound of 50,000 keys and automatic background TTL eviction (2 minutes)
 * to prevent heap memory leaks and CPU thrashing under high-cardinality IP traffic.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpRateLimitService implements RateLimitService {

    public static final int MAX_BUCKETS = 50_000;
    public static final long TTL_SECONDS = 120L; // 2 minutes

    static class TokenBucket {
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

        boolean isExpired(long nowSecond) {
            return (nowSecond - lastAccessedEpochSecond) > TTL_SECONDS;
        }
    }

    private final ConcurrentHashMap<String, TokenBucket> buckets = new ConcurrentHashMap<>();
    private final ScheduledExecutorService evictionScheduler;

    public NoOpRateLimitService() {
        log.info("Redis is disabled (app.redis.enabled=false). Initialized self-expiring bounded RateLimitService fallback (max={}, ttl={}s).",
                MAX_BUCKETS, TTL_SECONDS);
        this.evictionScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rate-limit-evictor");
            t.setDaemon(true);
            return t;
        });
        // Automatic background eviction runs every 30 seconds
        this.evictionScheduler.scheduleWithFixedDelay(this::evictDormantBuckets, 30, 30, TimeUnit.SECONDS);
    }

    @Override
    public boolean tryConsume(String rateType, String clientIp, int maxAllowedPerMinute) {
        return checkLimit(rateType, clientIp, maxAllowedPerMinute).allowed();
    }

    @Override
    public RateLimitResult checkLimit(String rateType, String clientIp, int maxAllowedPerMinute) {
        String key = (rateType != null ? rateType : "GLOBAL") + ":" + (clientIp != null ? clientIp : "UNKNOWN");

        TokenBucket bucket = buckets.get(key);
        if (bucket == null) {
            // Hard capacity safety guard before inserting a new key
            if (buckets.size() >= MAX_BUCKETS - 64) {
                evictDormantBuckets();
                while (buckets.size() >= MAX_BUCKETS - 64) {
                    var iterator = buckets.keySet().iterator();
                    int removed = 0;
                    while (iterator.hasNext() && removed < 64) {
                        buckets.remove(iterator.next());
                        removed++;
                    }
                    if (removed == 0) break;
                }
            }
            bucket = buckets.computeIfAbsent(key, k -> new TokenBucket());
        }
        return bucket.checkLimit(maxAllowedPerMinute);
    }

    public void evictDormantBuckets() {
        long nowSecond = Instant.now().getEpochSecond();
        int initialSize = buckets.size();
        buckets.entrySet().removeIf(entry -> entry.getValue().isExpired(nowSecond));
        int evicted = initialSize - buckets.size();
        if (evicted > 0) {
            log.debug("Evicted {} dormant rate-limit buckets. Remaining active: {}", evicted, buckets.size());
        }
    }

    public int getActiveBucketCount() {
        return buckets.size();
    }

    @PreDestroy
    public void shutdown() {
        evictionScheduler.shutdown();
        try {
            if (!evictionScheduler.awaitTermination(2, TimeUnit.SECONDS)) {
                evictionScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            evictionScheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
