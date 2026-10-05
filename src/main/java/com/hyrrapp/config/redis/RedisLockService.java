package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisLockService implements LockService {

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
    }

    @Override
    public LockHandle acquireLock(String domain, String resourceId, long expireSeconds) {
        if (!isOperational() || stringRedisTemplate == null) {
            return new LockHandle(this, domain, resourceId, null);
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
            log.warn("Failed to acquire Redis lock for key [{}]: {}", lockKey, ex.getMessage());
        }
        return null;
    }

    @Override
    public void releaseLock(String domain, String resourceId, String lockValue) {
        if (lockValue == null || !isOperational() || stringRedisTemplate == null) return;
        String lockKey = keyService.getLockKey(domain, resourceId);
        try {
            String currentValue = stringRedisTemplate.opsForValue().get(lockKey);
            if (lockValue.equals(currentValue)) {
                stringRedisTemplate.delete(lockKey);
                log.debug("Released Redis lock for key [{}]", lockKey);
            }
        } catch (Exception ex) {
            log.warn("Failed to release Redis lock for key [{}]: {}", lockKey, ex.getMessage());
        }
    }

    private boolean isOperational() {
        return redisProperties != null && redisProperties.isEnabled();
    }
}
