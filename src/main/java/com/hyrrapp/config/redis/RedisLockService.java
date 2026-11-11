package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

/**
 * Enterprise Redis Distributed Lock Service (Module 14).
 * Enforces atomic release via canonical Lua script (Antirez Redlock protocol)
 * preventing process A from deleting process B's lock following TTL expiration.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisLockService implements LockService {

    private static final String UNLOCK_LUA =
            "if redis.call('GET', KEYS[1]) == ARGV[1] then\n" +
            "    return redis.call('DEL', KEYS[1])\n" +
            "else\n" +
            "    return 0\n" +
            "end";
    private static final RedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(UNLOCK_LUA, Long.class);
    private static final String RENEW_LUA =
            "if redis.call('GET', KEYS[1]) == ARGV[1] then\n" +
            "    return redis.call('PEXPIRE', KEYS[1], ARGV[2])\n" +
            "else\n" +
            "    return 0\n" +
            "end";
    private static final RedisScript<Long> RENEW_SCRIPT = new DefaultRedisScript<>(RENEW_LUA, Long.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final RedisKeyService keyService;
    private final RedisProperties redisProperties;

    public RedisLockService(ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider,
                            RedisKeyService keyService,
                            RedisProperties redisProperties) {
        this.stringRedisTemplate = stringRedisTemplateProvider.getIfAvailable();
        this.keyService = keyService;
        this.redisProperties = redisProperties;
    }

    public static class LockHandle implements AutoCloseable {
        private final LockService lockService;
        private final String domain;
        private final String resourceId;
        private final String lockValue;

        public LockHandle(LockService lockService, String domain, String resourceId, String lockValue) {
            this.lockService = lockService;
            this.domain = domain;
            this.resourceId = resourceId;
            this.lockValue = lockValue;
        }

        @Override
        public void close() {
            if (lockService != null) {
                lockService.releaseLock(domain, resourceId, lockValue);
            }
        }

        public boolean renew(long expireSeconds) {
            return lockService == null || lockValue == null
                    || lockService.renewLock(domain, resourceId, lockValue, expireSeconds);
        }
    }

    private final java.util.concurrent.atomic.AtomicLong lastLockWarnEpochMs = new java.util.concurrent.atomic.AtomicLong(0);

    @Override
    public LockHandle acquireLock(String domain, String resourceId, long expireSeconds) {
        if (!isOperational()) {
            log.error("Refusing distributed lock [{}:{}]: Redis locking is disabled", domain, resourceId);
            return null;
        }
        if (stringRedisTemplate == null) {
            log.error("Refusing distributed lock [{}:{}]: Redis client is unavailable", domain, resourceId);
            return null;
        }
        String lockKey = keyService.getLockKey(domain, resourceId);
        String lockValue = UUID.randomUUID().toString();

        try {
            Boolean acquired = stringRedisTemplate.opsForValue()
                    .setIfAbsent(lockKey, lockValue, Duration.ofSeconds(expireSeconds));
            if (Boolean.TRUE.equals(acquired)) {
                log.debug("Acquired Redis lock for key [{}]", lockKey);
                return new LockHandle(this, domain, resourceId, lockValue);
            }
        } catch (Exception ex) {
            long now = System.currentTimeMillis();
            long last = lastLockWarnEpochMs.get();
            if (now - last > 30_000 && lastLockWarnEpochMs.compareAndSet(last, now)) {
                log.warn("Failed to acquire Redis lock for key [{}]: {} (further lock warnings suppressed for 30s)", lockKey, ex.getMessage());
            }
        }
        return null;
    }

    @Override
    public void releaseLock(String domain, String resourceId, String lockValue) {
        if (lockValue == null || !isOperational() || stringRedisTemplate == null) return;
        String lockKey = keyService.getLockKey(domain, resourceId);
        try {
            Long result = stringRedisTemplate.execute(
                    UNLOCK_SCRIPT,
                    Collections.singletonList(lockKey),
                    lockValue
            );
            if (result != null && result > 0) {
                log.debug("Atomically released Redis lock for key [{}]", lockKey);
            } else {
                log.debug("Redis lock for key [{}] was already expired or owned by another process", lockKey);
            }
        } catch (Exception ex) {
            long now = System.currentTimeMillis();
            long last = lastLockWarnEpochMs.get();
            if (now - last > 30_000 && lastLockWarnEpochMs.compareAndSet(last, now)) {
                log.warn("Failed to release Redis lock for key [{}]: {} (further lock warnings suppressed for 30s)", lockKey, ex.getMessage());
            }
        }
    }

    @Override
    public boolean renewLock(String domain, String resourceId, String lockValue, long expireSeconds) {
        if (lockValue == null || !isOperational() || stringRedisTemplate == null || expireSeconds <= 0) return false;
        String lockKey = keyService.getLockKey(domain, resourceId);
        try {
            Long renewed = stringRedisTemplate.execute(
                    RENEW_SCRIPT,
                    Collections.singletonList(lockKey),
                    lockValue,
                    Long.toString(Duration.ofSeconds(expireSeconds).toMillis())
            );
            return renewed != null && renewed > 0;
        } catch (Exception ex) {
            log.error("Failed to renew Redis lock for key [{}]: {}", lockKey, ex.getMessage(), ex);
            return false;
        }
    }

    private boolean isOperational() {
        return redisProperties != null && redisProperties.isEnabled();
    }
}
