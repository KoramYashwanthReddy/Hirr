package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpCacheService implements CacheService {

    public NoOpCacheService() {
        log.info("Redis cache is disabled (app.redis.enabled=false). Initialized NoOpCacheService development fallback.");
    }

    @Override
    public boolean set(String key, Object value, long timeoutSeconds) {
        return false;
    }

    @Override
    public boolean setString(String key, String value, long timeoutSeconds) {
        return false;
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        return Optional.empty();
    }

    @Override
    public Optional<String> getString(String key) {
        return Optional.empty();
    }

    @Override
    public boolean delete(String key) {
        return false;
    }

    @Override
    public void deletePattern(String pattern) {
        // Safe no-op
    }

    @Override
    public Long increment(String key, long delta, long ttlSeconds) {
        return null;
    }

    @Override
    public boolean hasKey(String key) {
        return false;
    }

    @Override
    public boolean isAvailable() {
        return false;
    }
}
