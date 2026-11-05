package com.hyrrapp.notification.redis;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * Module 37: AutoCloseable distributed lock handle.
 * Ensures locks are safely released when exiting try-with-resources blocks.
 * Enforces ownership verification on release to prevent stale owners from deleting new locks.
 */
@Slf4j
@Getter
public class NotificationLockHandle implements AutoCloseable {

    private final String domain;
    private final String resourceId;
    private final String lockKey;
    private final String lockValue;
    private final boolean acquired;
    private final long expireSeconds;
    private final NotificationDistributedLockService lockService;

    public NotificationLockHandle(String domain,
                                  String resourceId,
                                  String lockKey,
                                  String lockValue,
                                  boolean acquired,
                                  long expireSeconds,
                                  NotificationDistributedLockService lockService) {
        this.domain = domain;
        this.resourceId = resourceId;
        this.lockKey = lockKey;
        this.lockValue = lockValue;
        this.acquired = acquired;
        this.expireSeconds = expireSeconds;
        this.lockService = lockService;
    }

    public static NotificationLockHandle notAcquired(String domain, String resourceId, String lockKey) {
        return new NotificationLockHandle(domain, resourceId, lockKey, null, false, 0, null);
    }

    /**
     * Atomically renews the lock lease for additional seconds.
     */
    public boolean renew(long extraSeconds) {
        if (!acquired || lockService == null || lockValue == null) {
            return false;
        }
        return lockService.renewLock(this, extraSeconds);
    }

    @Override
    public void close() {
        if (acquired && lockService != null && lockValue != null) {
            try {
                lockService.releaseLock(this);
            } catch (Exception ex) {
                log.warn("Error releasing lock for key [{}]: {}", lockKey, ex.getMessage());
            }
        }
    }
}

