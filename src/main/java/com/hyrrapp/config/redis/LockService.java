package com.hyrrapp.config.redis;

public interface LockService {

    RedisLockService.LockHandle acquireLock(String domain, String resourceId, long expireSeconds);

    boolean renewLock(String domain, String resourceId, String lockValue, long expireSeconds);

    void releaseLock(String domain, String resourceId, String lockValue);
}
