package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Enterprise Redis Cache Service (Module 14).
 * Hardened with:
 * 1. Atomic Lua-script rate-limit counter increment and TTL initialization to eliminate orphaned perpetual counters.
 * 2. Non-blocking SCAN-based pattern deletion replacing blocking KEYS command.
 * 3. Graceful fallback on connection/serialization failure.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisCacheService implements CacheService {

    private static final String ATOMIC_INCR_EXPIRE_LUA =
            "local current = redis.call('INCRBY', KEYS[1], ARGV[1])\n" +
            "if current == tonumber(ARGV[1]) then\n" +
            "    redis.call('EXPIRE', KEYS[1], ARGV[2])\n" +
            "else\n" +
            "    local ttl = redis.call('TTL', KEYS[1])\n" +
            "    if ttl == -1 then\n" +
            "        redis.call('EXPIRE', KEYS[1], ARGV[2])\n" +
            "    end\n" +
            "end\n" +
            "return current";
    private static final RedisScript<Long> INCR_EXPIRE_SCRIPT = new DefaultRedisScript<>(ATOMIC_INCR_EXPIRE_LUA, Long.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisProperties redisProperties;

    public RedisCacheService(ObjectProvider<RedisTemplate<String, Object>> redisTemplateProvider,
                             ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider,
                             RedisProperties redisProperties) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        this.stringRedisTemplate = stringRedisTemplateProvider.getIfAvailable();
        this.redisProperties = redisProperties;
        log.info("Redis integration is enabled (app.redis.enabled=true). Initialized RedisCacheService with atomic Lua scripts and non-blocking SCAN.");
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

    /**
     * Non-blocking cursor-based SCAN deletion.
     * Prevents Redis single-thread latency spikes caused by blocking KEYS command.
     */
    @Override
    public void deletePattern(String pattern) {
        if (!isOperational() || stringRedisTemplate == null) return;
        try {
            ScanOptions options = ScanOptions.scanOptions().match(pattern).count(100).build();
            try (Cursor<String> cursor = stringRedisTemplate.scan(options)) {
                List<String> batch = new ArrayList<>();
                while (cursor.hasNext()) {
                    batch.add(cursor.next());
                    if (batch.size() >= 100) {
                        try {
                            stringRedisTemplate.unlink(batch);
                        } catch (Exception ex) {
                            stringRedisTemplate.delete(batch);
                        }
                        batch.clear();
                    }
                }
                if (!batch.isEmpty()) {
                    try {
                        stringRedisTemplate.unlink(batch);
                    } catch (Exception ex) {
                        stringRedisTemplate.delete(batch);
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Redis deletePattern failed for pattern [{}]: {}", pattern, ex.getMessage());
        }
    }

    /**
     * Executes atomic counter increment and TTL initialization via Lua script.
     * Guarantees that counters are never left orphaned without TTL even under high concurrency or node restart.
     */
    @Override
    public Long increment(String key, long delta, long ttlSeconds) {
        if (!isOperational() || stringRedisTemplate == null) return null;
        try {
            if (ttlSeconds > 0) {
                return stringRedisTemplate.execute(
                        INCR_EXPIRE_SCRIPT,
                        Collections.singletonList(key),
                        String.valueOf(delta),
                        String.valueOf(ttlSeconds)
                );
            } else {
                return stringRedisTemplate.opsForValue().increment(key, delta);
            }
        } catch (Exception ex) {
            log.warn("Redis atomic INCR failed for key [{}]: {}", key, ex.getMessage());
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
            if (stringRedisTemplate.getConnectionFactory() == null) return false;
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
