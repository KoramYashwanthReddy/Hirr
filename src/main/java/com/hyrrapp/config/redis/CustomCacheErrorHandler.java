package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.CacheErrorHandler;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
public class CustomCacheErrorHandler implements CacheErrorHandler {

    private final ConcurrentHashMap<String, AtomicLong> lastWarnTimes = new ConcurrentHashMap<>();
    private static final long WARN_THROTTLE_MS = 30_000L;

    private boolean shouldLog(String operation, String cacheName) {
        String key = operation + ":" + cacheName;
        long now = System.currentTimeMillis();
        AtomicLong last = lastWarnTimes.computeIfAbsent(key, k -> new AtomicLong(0));
        long prev = last.get();
        if (now - prev > WARN_THROTTLE_MS) {
            return last.compareAndSet(prev, now);
        }
        return false;
    }

    @Override
    public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
        String cacheName = cache != null ? cache.getName() : "unknown";
        if (shouldLog("GET", cacheName)) {
            log.warn("Redis Cache GET failed for cache [{}] and key [{}]. Falling back to authoritative database. Error: {} (further errors suppressed for 30s)",
                    cacheName, key, exception.getMessage());
        }
    }

    @Override
    public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
        String cacheName = cache != null ? cache.getName() : "unknown";
        if (shouldLog("PUT", cacheName)) {
            log.warn("Redis Cache PUT failed for cache [{}] and key [{}]. Error: {} (further errors suppressed for 30s)",
                    cacheName, key, exception.getMessage());
        }
    }

    @Override
    public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
        String cacheName = cache != null ? cache.getName() : "unknown";
        if (shouldLog("EVICT", cacheName)) {
            log.warn("Redis Cache EVICT failed for cache [{}] and key [{}]. Error: {} (further errors suppressed for 30s)",
                    cacheName, key, exception.getMessage());
        }
    }

    @Override
    public void handleCacheClearError(RuntimeException exception, Cache cache) {
        String cacheName = cache != null ? cache.getName() : "unknown";
        if (shouldLog("CLEAR", cacheName)) {
            log.warn("Redis Cache CLEAR failed for cache [{}]. Error: {} (further errors suppressed for 30s)",
                    cacheName, exception.getMessage());
        }
    }
}
