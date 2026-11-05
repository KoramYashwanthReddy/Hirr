package com.hyrrapp.notification.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Module 37: Enterprise Distributed Lock Service for Notification & Delivery.
 * Enforces atomic acquisition, lease expiry, and atomic Lua script release.
 * Prevents process A from releasing process B's lock following lease expiration.
 */
@Slf4j
@Service
public class NotificationDistributedLockService {

    private static final String UNLOCK_LUA =
            "if redis.call('GET', KEYS[1]) == ARGV[1] then\n" +
            "    return redis.call('DEL', KEYS[1])\n" +
            "else\n" +
            "    return 0\n" +
            "end";
    private static final RedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(UNLOCK_LUA, Long.class);

    private static final String RENEW_LUA =
            "if redis.call('GET', KEYS[1]) == ARGV[1] then\n" +
            "    return redis.call('EXPIRE', KEYS[1], ARGV[2])\n" +
            "else\n" +
            "    return 0\n" +
            "end";
    private static final RedisScript<Long> RENEW_SCRIPT = new DefaultRedisScript<>(RENEW_LUA, Long.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final NotificationRedisKeyService keyService;
    private final NotificationRedisProperties properties;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> metricsProvider;
    private final String workerId = "notif-node-" + UUID.randomUUID().toString().substring(0, 8);

    private final AtomicLong lastLockWarnEpochMs = new AtomicLong(0);

    // Single-instance in-memory lock fallback when Redis is explicitly disabled or unreachable
    private final ConcurrentHashMap<String, String> localHolderMap = new ConcurrentHashMap<>();

    @Autowired
    public NotificationDistributedLockService(
            ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider,
            NotificationRedisKeyService keyService,
            NotificationRedisProperties properties,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> metricsProvider) {
        this.stringRedisTemplate = stringRedisTemplateProvider != null ? stringRedisTemplateProvider.getIfAvailable() : null;
        this.keyService = keyService != null ? keyService : new NotificationRedisKeyService();
        this.properties = properties != null ? properties : new NotificationRedisProperties();
        this.metricsProvider = metricsProvider;
    }

    /**
     * Atomically acquires a distributed lock with lease expiration.
     *
     * @param domain        Functional domain (e.g. "scheduler", "digest", "workflow")
     * @param resourceId    Target resource identifier
     * @param expireSeconds Lease timeout in seconds
     * @return NotificationLockHandle (acquired=true if lock secured; acquired=false otherwise)
     */
    public NotificationLockHandle acquireLock(String domain, String resourceId, long expireSeconds) {
        String lockKey = keyService.getLockKey(domain, resourceId);
        long effectiveTtl = expireSeconds > 0 ? expireSeconds : properties.getLockDefaultTtlSeconds();

        // 1. Redis is available and configured
        if (stringRedisTemplate != null) {
            String lockValue = UUID.randomUUID().toString() + "@" + workerId;
            try {
                Boolean acquired = stringRedisTemplate.opsForValue()
                        .setIfAbsent(lockKey, lockValue, Duration.ofSeconds(effectiveTtl));

                if (Boolean.TRUE.equals(acquired)) {
                    log.debug("Acquired Redis distributed lock for key [{}] with TTL {}s", lockKey, effectiveTtl);
                    if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                        metricsProvider.getIfAvailable().recordLockAcquisition(domain, true);
                    }
                    return new NotificationLockHandle(domain, resourceId, lockKey, lockValue, true, effectiveTtl, this);
                } else {
                    log.debug("Failed to acquire Redis lock for key [{}]: already held by another owner", lockKey);
                    if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                        metricsProvider.getIfAvailable().recordLockAcquisition(domain, false);
                    }
                    return NotificationLockHandle.notAcquired(domain, resourceId, lockKey);
                }
            } catch (Exception ex) {
                throttleLockWarning(lockKey, ex.getMessage());
                // Fall back to fail-closed or in-memory fallback
            }
        }

        // 2. In-memory fallback if Redis is unconfigured or degraded
        if (properties.isFallbackToMemory()) {
            String fallbackToken = "local@" + UUID.randomUUID().toString() + "@" + workerId;
            String existing = localHolderMap.putIfAbsent(lockKey, fallbackToken);
            if (existing == null) {
                if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                    metricsProvider.getIfAvailable().recordLockAcquisition(domain, true);
                }
                return new NotificationLockHandle(domain, resourceId, lockKey, fallbackToken, true, effectiveTtl, this);
            }
        }

        if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
            metricsProvider.getIfAvailable().recordLockAcquisition(domain, false);
        }
        return NotificationLockHandle.notAcquired(domain, resourceId, lockKey);
    }

    /**
     * Atomically releases a lock verifying that the current owner token matches.
     * Prevents a stale owner from releasing another process's newly acquired lock.
     */
    public boolean releaseLock(NotificationLockHandle handle) {
        if (handle == null || !handle.isAcquired() || handle.getLockValue() == null) {
            return false;
        }

        String lockKey = handle.getLockKey();
        String lockValue = handle.getLockValue();

        // 1. Release in Redis if template is operational
        if (stringRedisTemplate != null && !lockValue.startsWith("local@")) {
            try {
                Long result = stringRedisTemplate.execute(
                        UNLOCK_SCRIPT,
                        Collections.singletonList(lockKey),
                        lockValue
                );
                boolean released = (result != null && result == 1L);
                if (released) {
                    log.debug("Successfully released Redis lock for key [{}]", lockKey);
                } else {
                    log.warn("Lock ownership mismatch or lease expired for key [{}]. Release aborted.", lockKey);
                }
                return released;
            } catch (Exception ex) {
                throttleLockWarning(lockKey, "Release error: " + ex.getMessage());
                return false;
            }
        }

        // 2. Release in local in-memory lock
        if (lockValue.startsWith("local@")) {
            return localHolderMap.remove(lockKey, lockValue);
        }

        return false;
    }

    /**
     * Atomically renews a lock lease if the ownership token matches.
     */
    public boolean renewLock(NotificationLockHandle handle, long extraSeconds) {
        if (handle == null || !handle.isAcquired() || handle.getLockValue() == null) {
            return false;
        }

        String lockKey = handle.getLockKey();
        String lockValue = handle.getLockValue();
        long extraTtl = extraSeconds > 0 ? extraSeconds : properties.getLockDefaultTtlSeconds();

        if (stringRedisTemplate != null && !lockValue.startsWith("local@")) {
            try {
                Long result = stringRedisTemplate.execute(
                        RENEW_SCRIPT,
                        Collections.singletonList(lockKey),
                        lockValue,
                        String.valueOf(extraTtl)
                );
                boolean renewed = (result != null && result == 1L);
                if (renewed) {
                    log.debug("Renewed Redis lock lease for key [{}] by {}s", lockKey, extraTtl);
                } else {
                    log.warn("Failed to renew lock for key [{}]: lease expired or ownership lost", lockKey);
                }
                return renewed;
            } catch (Exception ex) {
                throttleLockWarning(lockKey, "Renew error: " + ex.getMessage());
                return false;
            }
        }

        // In-memory locks do not expire unless released
        return lockValue.startsWith("local@") && lockValue.equals(localHolderMap.get(lockKey));
    }

    /**
     * Checks if a lock key is currently held in Redis.
     */
    public boolean isLockHeld(String domain, String resourceId) {
        String lockKey = keyService.getLockKey(domain, resourceId);
        if (stringRedisTemplate != null) {
            try {
                return Boolean.TRUE.equals(stringRedisTemplate.hasKey(lockKey));
            } catch (Exception ex) {
                throttleLockWarning(lockKey, "Check error: " + ex.getMessage());
            }
        }
        return localHolderMap.containsKey(lockKey);
    }

    private void throttleLockWarning(String key, String reason) {
        long now = System.currentTimeMillis();
        long last = lastLockWarnEpochMs.get();
        if (now - last > properties.getWarningThrottleIntervalMs() && lastLockWarnEpochMs.compareAndSet(last, now)) {
            log.warn("Redis distributed lock failure for key [{}]: {} (further warnings throttled for {}s)",
                    key, reason, properties.getWarningThrottleIntervalMs() / 1000);
        }
    }
}
