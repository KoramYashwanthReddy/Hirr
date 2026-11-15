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

    private final java.util.concurrent.atomic.AtomicLong lastFailureLogEpochMs = new java.util.concurrent.atomic.AtomicLong(0);
    private volatile boolean circuitOpen = false;
    private volatile long circuitOpenUntilEpochMs = 0L;
    private static final long CIRCUIT_COOLDOWN_MS = 10_000L;
    private static final long LOG_THROTTLE_MS = 30_000L;

    @org.springframework.beans.factory.annotation.Autowired
    public RedisCacheService(ObjectProvider<RedisTemplate<String, Object>> redisTemplateProvider,
                             ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider,
                             RedisProperties redisProperties) {
        this.redisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
        this.stringRedisTemplate = stringRedisTemplateProvider != null ? stringRedisTemplateProvider.getIfAvailable() : null;
        this.redisProperties = redisProperties;
        log.info("Redis integration is enabled (app.redis.enabled=true). Initialized RedisCacheService with atomic Lua scripts, non-blocking SCAN, and circuit breaker.");
    }

    public RedisCacheService(RedisTemplate<String, Object> redisTemplate,
                             StringRedisTemplate stringRedisTemplate,
                             RedisProperties redisProperties) {
        this.redisTemplate = redisTemplate;
        this.stringRedisTemplate = stringRedisTemplate;
        this.redisProperties = redisProperties != null ? redisProperties : new RedisProperties();
    }

    private boolean isHealthy() {
        if (!isOperational()) return false;
        if (circuitOpen) {
            long now = System.currentTimeMillis();
            if (now < circuitOpenUntilEpochMs) {
                return false; // Fast-fail immediately in 0ms without thread stalling
            }
            // Cooldown passed: allow single probe attempt
            circuitOpen = false;
        }
        return true;
    }

    private void handleFailure(String operation, String key, Exception ex) {
        circuitOpen = true;
        circuitOpenUntilEpochMs = System.currentTimeMillis() + CIRCUIT_COOLDOWN_MS;
        long now = System.currentTimeMillis();
        long last = lastFailureLogEpochMs.get();
        if (now - last > LOG_THROTTLE_MS) {
            if (lastFailureLogEpochMs.compareAndSet(last, now)) {
                log.warn("{} failed for key [{}]: {} (degraded mode active; further warnings suppressed for 30s)",
                        operation, key, ex.getMessage());
            }
        }
    }

    private void recordSuccess() {
        if (circuitOpen) {
            circuitOpen = false;
            log.info("Redis connectivity restored. Resumed normal operational caching.");
        }
    }

    @Override
    public boolean set(String key, Object value, long timeoutSeconds) {
        if (!isHealthy() || redisTemplate == null) return false;
        try {
            redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(timeoutSeconds));
            recordSuccess();
            return true;
        } catch (Exception ex) {
            handleFailure("Redis SET", key, ex);
            return false;
        }
    }

    @Override
    public boolean setString(String key, String value, long timeoutSeconds) {
        if (!isHealthy() || stringRedisTemplate == null) return false;
        try {
            stringRedisTemplate.opsForValue().set(key, value, Duration.ofSeconds(timeoutSeconds));
            recordSuccess();
            return true;
        } catch (Exception ex) {
            handleFailure("Redis setString", key, ex);
            return false;
        }
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        if (!isHealthy() || redisTemplate == null) return Optional.empty();
        try {
            Object obj = redisTemplate.opsForValue().get(key);
            recordSuccess();
            if (obj != null && type.isInstance(obj)) {
                return Optional.of(type.cast(obj));
            }
        } catch (Exception ex) {
            handleFailure("Redis GET", key, ex);
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> getString(String key) {
        if (!isHealthy() || stringRedisTemplate == null) return Optional.empty();
        try {
            String val = stringRedisTemplate.opsForValue().get(key);
            recordSuccess();
            return Optional.ofNullable(val);
        } catch (Exception ex) {
            handleFailure("Redis getString", key, ex);
            return Optional.empty();
        }
    }

    @Override
    public boolean delete(String key) {
        if (!isHealthy()) return false;
        try {
            if (redisTemplate != null) redisTemplate.delete(key);
            if (stringRedisTemplate != null) stringRedisTemplate.delete(key);
            recordSuccess();
            return true;
        } catch (Exception ex) {
            handleFailure("Redis DELETE", key, ex);
            return false;
        }
    }

    /**
     * Non-blocking cursor-based SCAN deletion.
     * Prevents Redis single-thread latency spikes caused by blocking KEYS command.
     */
    @Override
    public void deletePattern(String pattern) {
        if (!isHealthy() || stringRedisTemplate == null) return;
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
            recordSuccess();
        } catch (Exception ex) {
            handleFailure("Redis deletePattern", pattern, ex);
        }
    }

    /**
     * Executes atomic counter increment and TTL initialization via Lua script.
     * Guarantees that counters are never left orphaned without TTL even under high concurrency or node restart.
     */
    @Override
    public Long increment(String key, long delta, long ttlSeconds) {
        if (!isHealthy() || stringRedisTemplate == null) return null;
        try {
            Long result;
            if (ttlSeconds > 0) {
                result = stringRedisTemplate.execute(
                        INCR_EXPIRE_SCRIPT,
                        Collections.singletonList(key),
                        String.valueOf(delta),
                        String.valueOf(ttlSeconds)
                );
            } else {
                result = stringRedisTemplate.opsForValue().increment(key, delta);
            }
            recordSuccess();
            return result;
        } catch (Exception ex) {
            handleFailure("Redis atomic INCR", key, ex);
            return null;
        }
    }

    @Override
    public boolean hasKey(String key) {
        if (!isHealthy() || stringRedisTemplate == null) {
            throw new IllegalStateException("Redis is unavailable for security-state lookup");
        }
        try {
            boolean exists = Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
            recordSuccess();
            return exists;
        } catch (Exception ex) {
            handleFailure("Redis HASKEY", key, ex);
            throw new IllegalStateException("Redis security-state lookup failed", ex);
        }
    }

    @Override
    public boolean isAvailable() {
        return isRedisAvailable();
    }

    public boolean isRedisAvailable() {
        if (!isOperational() || stringRedisTemplate == null) return false;
        if (circuitOpen && System.currentTimeMillis() < circuitOpenUntilEpochMs) {
            return false;
        }
        try {
            if (stringRedisTemplate.getConnectionFactory() == null) return false;
            String ping = stringRedisTemplate.getConnectionFactory().getConnection().ping();
            boolean ok = "PONG".equalsIgnoreCase(ping);
            if (ok) recordSuccess();
            return ok;
        } catch (Exception ex) {
            handleFailure("Redis PING", "healthcheck", ex);
            return false;
        }
    }

    private boolean isOperational() {
        return redisProperties != null && redisProperties.isEnabled();
    }
}
