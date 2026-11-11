package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpLockService implements LockService {

    public NoOpLockService() {
        log.info("Redis lock service is disabled (app.redis.enabled=false). Initialized NoOpLockService fallback.");
    }

    @Override
    public RedisLockService.LockHandle acquireLock(String domain, String resourceId, long expireSeconds) {
        return new RedisLockService.LockHandle(null, domain, resourceId, null);
    }

    @Override
    public boolean renewLock(String domain, String resourceId, String lockValue, long expireSeconds) {
        return true;
    }

    @Override
    public void releaseLock(String domain, String resourceId, String lockValue) {
        // Safe no-op
    }
}
