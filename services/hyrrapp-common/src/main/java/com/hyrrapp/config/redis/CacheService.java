package com.hyrrapp.config.redis;

import java.util.Optional;

public interface CacheService {

    boolean set(String key, Object value, long timeoutSeconds);

    boolean setString(String key, String value, long timeoutSeconds);

    <T> Optional<T> get(String key, Class<T> type);

    Optional<String> getString(String key);

    boolean delete(String key);

    void deletePattern(String pattern);

    Long increment(String key, long delta, long ttlSeconds);

    boolean hasKey(String key);

    boolean isAvailable();
}

