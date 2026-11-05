package com.hyrrapp.notification.enforcement;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 28: Bounded Local In-Memory Rate Limiter Fallback.
 * Activates when Redis is unreachable or unconfigured, preventing memory leaks
 * via bounded LRU cache eviction while maintaining strict request throttling.
 */
@Slf4j
@Component
public class BoundedNotificationLocalRateLimiter {

    private final int maxEntries;
    private final Map<String, WindowCounter> cache;

    public BoundedNotificationLocalRateLimiter() {
        this(1000);
    }

    public BoundedNotificationLocalRateLimiter(int maxEntries) {
        this.maxEntries = maxEntries;
        this.cache = new LinkedHashMap<String, WindowCounter>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, WindowCounter> eldest) {
                return size() > BoundedNotificationLocalRateLimiter.this.maxEntries;
            }
        };
    }

    private static class WindowCounter {
        long windowStartEpochSec;
        int count;

        WindowCounter(long windowStartEpochSec, int count) {
            this.windowStartEpochSec = windowStartEpochSec;
            this.count = count;
        }
    }

    public synchronized NotificationRateLimitResult tryConsume(
            String key, String tier, int limit, int windowSeconds) {
        long nowSec = System.currentTimeMillis() / 1000;
        WindowCounter counter = cache.get(key);

        if (counter == null || (nowSec - counter.windowStartEpochSec) >= windowSeconds) {
            cache.put(key, new WindowCounter(nowSec, 1));
            return NotificationRateLimitResult.allowed(tier, limit, limit - 1, windowSeconds, true, key);
        }

        long resetSeconds = Math.max(1, windowSeconds - (nowSec - counter.windowStartEpochSec));

        if (counter.count < limit) {
            counter.count++;
            long remaining = limit - counter.count;
            return NotificationRateLimitResult.allowed(tier, limit, remaining, resetSeconds, true, key);
        } else {
            return NotificationRateLimitResult.rejected(tier, limit, resetSeconds, true, key);
        }
    }
}

