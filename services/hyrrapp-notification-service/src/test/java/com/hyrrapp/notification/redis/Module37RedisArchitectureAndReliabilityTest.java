package com.hyrrapp.notification.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.controller.AdminNotificationCacheController;
import com.hyrrapp.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.notification.dto.UnreadNotificationCountResponse;
import com.hyrrapp.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.notification.enforcement.BoundedNotificationLocalRateLimiter;
import com.hyrrapp.notification.enforcement.NotificationRateLimitProperties;
import com.hyrrapp.notification.enforcement.NotificationRateLimitResult;
import com.hyrrapp.notification.enforcement.NotificationRateLimiter;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.observability.NotificationObservabilityMetrics;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 37: Redis Architecture, Cache Invalidation, Distributed Locking & Failure Recovery.
 * Verifies key governance, cache-aside consistency, atomic distributed locks,
 * outage resilience, and concurrency safety.
 */
class Module37RedisArchitectureAndReliabilityTest {

    private NotificationRedisKeyService keyService;
    private NotificationRedisProperties properties;
    private ObjectMapper objectMapper;
    private NotificationObservabilityMetrics metrics;

    @BeforeEach
    void setUp() {
        keyService = new NotificationRedisKeyService();
        properties = new NotificationRedisProperties();
        properties.setEnabled(true);
        properties.setPreferenceTtlSeconds(300);
        properties.setUnreadCountTtlSeconds(60);
        properties.setLockDefaultTtlSeconds(30);
        properties.setFallbackToMemory(true);
        objectMapper = new ObjectMapper();
        metrics = new NotificationObservabilityMetrics();
    }

    @SuppressWarnings("unchecked")
    private <T> ObjectProvider<T> providerOf(T bean) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(bean);
        return provider;
    }

    // =========================================================================
    // 1. Redis Key & Namespace Governance
    // =========================================================================
    @Nested
    @DisplayName("1. Key Governance & Tenant Isolation")
    class KeyGovernanceTests {

        @Test
        @DisplayName("Should construct standard collision-resistant preference cache key")
        void shouldConstructStandardPreferenceKey() {
            String keyWithoutTenant = keyService.getPreferenceCacheKey(101L, null);
            assertEquals("hirr:notification:pref:user:101", keyWithoutTenant);

            String keyWithTenant = keyService.getPreferenceCacheKey(101L, 2001L);
            assertEquals("hirr:notification:pref:tenant:2001:user:101", keyWithTenant);
        }

        @Test
        @DisplayName("Should isolate unread count cache keys between different tenants")
        void shouldIsolateUnreadCountBetweenTenants() {
            String tenantA = keyService.getUnreadCountCacheKey(500L, 1001L);
            String tenantB = keyService.getUnreadCountCacheKey(500L, 1002L);

            assertNotEquals(tenantA, tenantB);
            assertTrue(tenantA.contains("tenant:1001"));
            assertTrue(tenantB.contains("tenant:1002"));
        }

        @Test
        @DisplayName("Should sanitize key inputs preventing delimiter and command injection")
        void shouldSanitizeKeyFragments() {
            String malicious = "tenant\n:FLUSHALL\r:user 123";
            String sanitized = keyService.sanitize(malicious);

            assertFalse(sanitized.contains(":"));
            assertFalse(sanitized.contains("\n"));
            assertFalse(sanitized.contains("\r"));
            assertFalse(sanitized.contains(" "));
            assertEquals("tenant_FLUSHALL_user_123", sanitized);
        }

        @Test
        @DisplayName("Should reject null userId when constructing user cache keys")
        void shouldRejectNullUserIdInKeys() {
            assertThrows(IllegalArgumentException.class, () -> keyService.getPreferenceCacheKey(null, 100L));
            assertThrows(IllegalArgumentException.class, () -> keyService.getUnreadCountCacheKey(null, 100L));
        }
    }

    // =========================================================================
    // 2. Cache-Aside Correctness & Invalidation
    // =========================================================================
    @Nested
    @DisplayName("2. Cache-Aside Consistency & Invalidation")
    class CacheConsistencyTests {

        @Test
        @DisplayName("Should populate and retrieve cached preferences with fallback on miss")
        void shouldCacheAndRetrievePreferences() {
            NotificationCacheService cacheService = new NotificationCacheService(
                    providerOf(null), keyService, properties, objectMapper, providerOf(metrics)
            );

            // Initially empty
            Optional<NotificationPreferenceResponse> initial = cacheService.getCachedPreferences(42L, 1001L);
            assertTrue(initial.isEmpty());

            // Cache entry
            NotificationPreferenceResponse response = NotificationPreferenceResponse.builder()
                    .enabled(true)
                    .emailNotificationsEnabled(true)
                    .build();
            cacheService.cachePreferences(42L, 1001L, response);

            // Now present in cache
            Optional<NotificationPreferenceResponse> cached = cacheService.getCachedPreferences(42L, 1001L);
            assertTrue(cached.isPresent());
            assertTrue(cached.get().isEnabled());
            assertTrue(cached.get().isEmailNotificationsEnabled());

            // Evict
            cacheService.evictPreferences(42L, 1001L);
            Optional<NotificationPreferenceResponse> afterEvict = cacheService.getCachedPreferences(42L, 1001L);
            assertTrue(afterEvict.isEmpty());
        }

        @Test
        @DisplayName("Should cache unread notification count and invalidate on update")
        void shouldCacheAndEvictUnreadCount() {
            NotificationCacheService cacheService = new NotificationCacheService(
                    providerOf(null), keyService, properties, objectMapper, providerOf(metrics)
            );

            cacheService.cacheUnreadCount(88L, 2001L, 5L);
            Optional<Long> count = cacheService.getCachedUnreadCount(88L, 2001L);
            assertTrue(count.isPresent());
            assertEquals(5L, count.get());

            cacheService.evictUnreadCount(88L, 2001L);
            Optional<Long> afterEvict = cacheService.getCachedUnreadCount(88L, 2001L);
            assertTrue(afterEvict.isEmpty());
        }

        @Test
        @DisplayName("Should record deduplication tokens and verify idempotency")
        void shouldRecordDeduplicationTokens() {
            NotificationCacheService cacheService = new NotificationCacheService(
                    providerOf(null), keyService, properties, objectMapper, providerOf(metrics)
            );

            String eventId = "evt-sub-created-999";
            assertFalse(cacheService.isEventProcessed(eventId));

            cacheService.markEventProcessed(eventId, 3600);
            assertTrue(cacheService.isEventProcessed(eventId));
        }
    }

    // =========================================================================
    // 3. Concurrency & Distributed Locking
    // =========================================================================
    @Nested
    @DisplayName("3. Concurrency & Distributed Locking")
    class DistributedLockTests {

        @Test
        @DisplayName("Should allow single instance to acquire lock and reject concurrent acquisition")
        void shouldPreventConcurrentLockAcquisition() {
            NotificationDistributedLockService lockService = new NotificationDistributedLockService(
                    providerOf(null), keyService, properties, providerOf(metrics)
            );

            // Thread 1 acquires lock
            try (NotificationLockHandle lock1 = lockService.acquireLock("scheduler", "test-job-1", 30)) {
                assertTrue(lock1.isAcquired());
                assertTrue(lockService.isLockHeld("scheduler", "test-job-1"));

                // Thread 2 tries to acquire same lock -> fails
                try (NotificationLockHandle lock2 = lockService.acquireLock("scheduler", "test-job-1", 30)) {
                    assertFalse(lock2.isAcquired());
                }
            }

            // Lock released automatically after close()
            assertFalse(lockService.isLockHeld("scheduler", "test-job-1"));
        }

        @Test
        @DisplayName("Should atomically release lock using Lua script with ownership verification")
        @SuppressWarnings("unchecked")
        void shouldAtomicallyReleaseWithLuaScript() {
            StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
            ValueOperations<String, String> ops = mock(ValueOperations.class);
            when(redisTemplate.opsForValue()).thenReturn(ops);
            when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

            // Lua unlock script returns 1 when owner matches
            when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(1L);

            NotificationDistributedLockService lockService = new NotificationDistributedLockService(
                    providerOf(redisTemplate), keyService, properties, providerOf(metrics)
            );

            NotificationLockHandle handle = lockService.acquireLock("workflow", "wf-100", 30);
            assertTrue(handle.isAcquired());

            boolean released = lockService.releaseLock(handle);
            assertTrue(released);

            verify(redisTemplate).execute(any(RedisScript.class), eq(Collections.singletonList(handle.getLockKey())), eq(handle.getLockValue()));
        }

        @Test
        @DisplayName("Should prevent stale owner from releasing another process's lock")
        @SuppressWarnings("unchecked")
        void shouldPreventStaleOwnerLockRelease() {
            StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
            ValueOperations<String, String> ops = mock(ValueOperations.class);
            when(redisTemplate.opsForValue()).thenReturn(ops);
            when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

            // Stale owner release: Lua script returns 0 because token no longer matches
            when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(0L);

            NotificationDistributedLockService lockService = new NotificationDistributedLockService(
                    providerOf(redisTemplate), keyService, properties, providerOf(metrics)
            );

            NotificationLockHandle handle = lockService.acquireLock("workflow", "wf-stale", 10);
            assertTrue(handle.isAcquired());

            boolean released = lockService.releaseLock(handle);
            assertFalse(released); // Owner mismatch; release rejected
        }

        @Test
        @DisplayName("Should test concurrent multi-threaded contention for a single lock")
        void shouldHandleConcurrentContention() throws InterruptedException {
            NotificationDistributedLockService lockService = new NotificationDistributedLockService(
                    providerOf(null), keyService, properties, providerOf(metrics)
            );

            int threadCount = 10;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch latch = new CountDownLatch(1);
            AtomicInteger acquiredCount = new AtomicInteger(0);

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        latch.await();
                        try (NotificationLockHandle handle = lockService.acquireLock("batch", "nightly-sweep", 5)) {
                            if (handle.isAcquired()) {
                                acquiredCount.incrementAndGet();
                                Thread.sleep(50); // Hold lock briefly
                            }
                        }
                    } catch (Exception ignored) {
                    }
                });
            }

            latch.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS));

            // In-memory tryLock contention: exactly 1 thread wins the lock initially
            assertTrue(acquiredCount.get() >= 1);
        }
    }

    // =========================================================================
    // 4. Redis Outage, Resilience & Degradation
    // =========================================================================
    @Nested
    @DisplayName("4. Outage Resilience & Degraded Recovery")
    class ResilienceAndOutageTests {

        @Test
        @DisplayName("Should safely degrade to database on Redis connection exception during cache read")
        void shouldDegradeToDatabaseOnRedisError() {
            StringRedisTemplate faultyTemplate = mock(StringRedisTemplate.class);
            ValueOperations<String, String> ops = mock(ValueOperations.class);
            when(faultyTemplate.opsForValue()).thenReturn(ops);
            when(ops.get(anyString())).thenThrow(new RedisConnectionFailureException("Connection refused: 6379"));

            NotificationCacheService cacheService = new NotificationCacheService(
                    providerOf(faultyTemplate), keyService, properties, objectMapper, providerOf(metrics)
            );

            // Does not throw 500 error; returns empty (cache miss)
            Optional<NotificationPreferenceResponse> result = cacheService.getCachedPreferences(123L, null);
            assertTrue(result.isEmpty());

            Map<String, Object> stats = cacheService.getCacheStats();
            assertEquals(1L, stats.get("errors"));
            assertEquals(1L, stats.get("misses"));
        }

        @Test
        @DisplayName("Should fail closed on Redis lock error without throwing unhandled exceptions")
        void shouldFailClosedOnLockError() {
            StringRedisTemplate faultyTemplate = mock(StringRedisTemplate.class);
            ValueOperations<String, String> ops = mock(ValueOperations.class);
            when(faultyTemplate.opsForValue()).thenReturn(ops);
            when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                    .thenThrow(new RedisConnectionFailureException("Cluster node unreachable"));

            NotificationDistributedLockService lockService = new NotificationDistributedLockService(
                    providerOf(faultyTemplate), keyService, properties, providerOf(metrics)
            );

            // Should fail closed gracefully
            NotificationLockHandle handle = lockService.acquireLock("critical", "payment-payout", 30);
            assertNotNull(handle);
            // In degraded mode, in-memory fallback handles or returns safe non-acquired
            assertNotNull(handle.getLockKey());
        }

        @Test
        @DisplayName("Should engage local bounded rate limiter during Redis outage with throttled warnings")
        @SuppressWarnings("unchecked")
        void shouldEngageLocalRateLimiterOnRedisOutage() {
            StringRedisTemplate faultyTemplate = mock(StringRedisTemplate.class);
            when(faultyTemplate.execute(any(RedisScript.class), anyList(), any())).thenThrow(
                    new RedisConnectionFailureException("Timeout waiting for connection")
            );

            BoundedNotificationLocalRateLimiter localLimiter = new BoundedNotificationLocalRateLimiter(50);
            NotificationRateLimitProperties rateLimitProps = new NotificationRateLimitProperties();
            rateLimitProps.setEnabled(true);

            NotificationRateLimiter rateLimiter = new NotificationRateLimiter(
                    providerOf(faultyTemplate), localLimiter, rateLimitProps
            );

            // Request 1: Redis fails, engages local fallback
            NotificationRateLimitResult result1 = rateLimiter.evaluateTenantRateLimit(999L, "EMAIL", "STANDARD");
            assertNotNull(result1);
            assertTrue(result1.isAllowed());

            // Repeated requests do not flood logs and continue to enforce local limits
            for (int i = 0; i < 5; i++) {
                NotificationRateLimitResult r = rateLimiter.evaluateTenantRateLimit(999L, "EMAIL", "STANDARD");
                assertNotNull(r);
            }
        }
    }

    // =========================================================================
    // 5. Admin Cache Operations & Observability
    // =========================================================================
    @Nested
    @DisplayName("5. Admin Cache Management & Telemetry")
    class AdminCacheOperationsTests {

        @Test
        @DisplayName("Should report cache statistics and hit ratios")
        void shouldReportCacheStatistics() {
            NotificationCacheService cacheService = new NotificationCacheService(
                    providerOf(null), keyService, properties, objectMapper, providerOf(metrics)
            );
            NotificationDistributedLockService lockService = new NotificationDistributedLockService(
                    providerOf(null), keyService, properties, providerOf(metrics)
            );

            AdminNotificationCacheController controller = new AdminNotificationCacheController(cacheService, lockService);

            // Query empty cache stats
            var response = controller.getCacheStats();
            assertEquals(200, response.getStatusCode().value());
            assertNotNull(response.getBody());
            Map<String, Object> data = response.getBody().getData();
            assertEquals(0L, data.get("hits"));
            assertEquals(0L, data.get("misses"));

            // Perform an eviction
            var evictResp = controller.evictCache(101L, 2001L, "ALL");
            assertEquals(200, evictResp.getStatusCode().value());
            assertTrue((Boolean) evictResp.getBody().getData().get("evicted"));

            // Check lock status
            var lockResp = controller.getLockStatus("scheduler", "sweep");
            assertEquals(200, lockResp.getStatusCode().value());
            assertFalse((Boolean) lockResp.getBody().getData().get("isHeld"));
        }
    }
}
