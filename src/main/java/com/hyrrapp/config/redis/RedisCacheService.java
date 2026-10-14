package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisCacheService implements CacheService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisProperties redisProperties;

    public RedisCacheService(ObjectProvider<RedisTemplate<String, Object>> redisTemplateProvider,
                             ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider,
                             RedisProperties redisProperties) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.stringRedisTemplate = stringRedisTemplateProvider.getIfAvailable();
        this.redisProperties = redisProperties;
        log.info("Redis integration is enabled (app.redis.enabled=true). Initialized RedisCacheService.");
    }

    @Override
    public boolean set(String key, Object value, long timeoutSeconds) {
        if (!isOperational() || redisTemplate == null) return false;
        try {
            redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(timeoutSeconds));
            return true;
        } catch (Exception ex) {
            log.warn("Redis SET failed for key [{}]: {}", key, ex.getMessage());
            return false;
        }
    }

    @Override
    public boolean setString(String key, String value, long timeoutSeconds) {
        if (!isOperational() || stringRedisTemplate == null) return false;
        try {
            stringRedisTemplate.opsForValue().set(key, value, Duration.ofSeconds(timeoutSeconds));
            return true;
        } catch (Exception ex) {
            log.warn("Redis setString failed for key [{}]: {}", key, ex.getMessage());
            return false;
        }
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        if (!isOperational() || redisTemplate == null) return Optional.empty();
        try {
            Object obj = redisTemplate.opsForValue().get(key);
            if (obj != null && type.isInstance(obj)) {
                return Optional.of(type.cast(obj));
            }
        } catch (Exception ex) {
            log.warn("Redis GET failed for key [{}]: {}", key, ex.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> getString(String key) {
        if (!isOperational() || stringRedisTemplate == null) return Optional.empty();
        try {
            String val = stringRedisTemplate.opsForValue().get(key);
            return Optional.ofNullable(val);
        } catch (Exception ex) {
            log.warn("Redis getString failed for key [{}]: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean delete(String key) {
        if (!isOperational()) return false;
        try {
            if (redisTemplate != null) redisTemplate.delete(key);
            if (stringRedisTemplate != null) stringRedisTemplate.delete(key);
            return true;
        } catch (Exception ex) {
            log.warn("Redis DELETE failed for key [{}]: {}", key, ex.getMessage());
            return false;
        }
    }

    @Override
    public void deletePattern(String pattern) {
        if (!isOperational() || stringRedisTemplate == null) return;
        try {
            Set<String> keys = stringRedisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
            }
        } catch (Exception ex) {
            log.warn("Redis deletePattern failed for pattern [{}]: {}", pattern, ex.getMessage());
        }
    }

    @Override
    public Long increment(String key, long delta, long ttlSeconds) {
        if (!isOperational() || stringRedisTemplate == null) return null;
        try {
            Long current = stringRedisTemplate.opsForValue().increment(key, delta);
            if (current != null && current == 1 && ttlSeconds > 0) {
                stringRedisTemplate.expire(key, ttlSeconds, TimeUnit.SECONDS);
            }
            return current;
        } catch (Exception ex) {
            log.warn("Redis INCR failed for key [{}]: {}", key, ex.getMessage());
            return null;
        }
    }

    @Override
    public boolean hasKey(String key) {
        if (!isOperational() || stringRedisTemplate == null) {
            throw new IllegalStateException("Redis is unavailable for security-state lookup");
        }
        try {
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
        } catch (Exception ex) {
            log.warn("Redis HASKEY failed for key [{}]: {}", key, ex.getMessage());
            throw new IllegalStateException("Redis security-state lookup failed", ex);
        }
    }

    @Override
    public boolean isAvailable() {
        return isRedisAvailable();
    }

    public boolean isRedisAvailable() {
        if (!isOperational() || stringRedisTemplate == null) return false;
        try {
            String ping = stringRedisTemplate.getConnectionFactory().getConnection().ping();
            return "PONG".equalsIgnoreCase(ping);
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean isOperational() {
        return redisProperties != null && redisProperties.isEnabled();
    }
}
