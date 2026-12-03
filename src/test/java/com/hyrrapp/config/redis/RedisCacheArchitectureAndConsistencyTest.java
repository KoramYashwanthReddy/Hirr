package com.hyrrapp.config.redis;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@DisplayName("Module 14: Redis Cache Architecture and Distributed Cache Consistency Test")
class RedisCacheArchitectureAndConsistencyTest {

    @Autowired
    private RedisKeyService redisKeyService;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private InvalidationFailureTracker failureTracker;

    @Autowired
    private RedisCacheObservabilityMetrics observabilityMetrics;

    @Autowired
    private TenantDataIsolationGuard tenantGuard;

    @BeforeEach
    void setUp() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TenantContextHolder.clear();
        failureTracker.clear();
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TenantContextHolder.clear();
        failureTracker.clear();
    }

    @Test
    @DisplayName("Module 14.1: Cache-Aside read correctly handles hits, misses, and database loader invocation")
    void testCacheAsideReadHitMissAndDbFallback() {
        // Create an in-memory test cache service
        TestInMemoryCacheService testCache = new TestInMemoryCacheService();
        CacheAsideService cacheAside = new CacheAsideService(testCache, null, null);

        AtomicInteger dbHits = new AtomicInteger(0);

        // First call: cache miss -> loads from database supplier
        Optional<String> firstResult = cacheAside.getOrLoad(
                "job_details",
                "hirr:test:job:100",
                Duration.ofMinutes(5),
                String.class,
                () -> {
                    dbHits.incrementAndGet();
                    return Optional.of("Senior Backend Engineer");
                }
        );

        assertThat(firstResult).isPresent().contains("Senior Backend Engineer");
        assertThat(dbHits.get()).isEqualTo(1);
        assertThat(testCache.get("hirr:test:job:100", String.class)).contains("Senior Backend Engineer");

        // Second call: cache hit -> served from cache, dbSupplier NOT invoked
        Optional<String> secondResult = cacheAside.getOrLoad(
                "job_details",
                "hirr:test:job:100",
                Duration.ofMinutes(5),
                String.class,
                () -> {
                    dbHits.incrementAndGet();
                    return Optional.of("Senior Backend Engineer");
                }
        );

        assertThat(secondResult).isPresent().contains("Senior Backend Engineer");
        assertThat(dbHits.get()).isEqualTo(1); // Still 1, served from cache!
    }

    @Test
    @DisplayName("Module 14.2: Tenant-scoped cache keys prevent cross-tenant key collisions")
    void testTenantScopedCacheKeyIsolation() {
        Long tenantA = 101L;
        Long tenantB = 202L;
        Long jobId = 777L;

        String keyTenantA = redisKeyService.getTenantScopedKey(tenantA, "jobs", "detail", jobId);
        String keyTenantB = redisKeyService.getTenantScopedKey(tenantB, "jobs", "detail", jobId);

        assertThat(keyTenantA).isNotEqualTo(keyTenantB);
        assertThat(keyTenantA).contains("t:101:jobs:detail:777:v1");
        assertThat(keyTenantB).contains("t:202:jobs:detail:777:v1");

        String patternA = redisKeyService.getTenantPattern(tenantA, "jobs");
        assertThat(patternA).isEqualTo("hirr:tenant:t:101:jobs:*");
    }

    @Test
    @DisplayName("Module 14.3: Tenant authorization barrier prevents cross-tenant access to cached data")
    void testTenantAuthorizationBarrierPreventsCacheLeakage() {
        // Active session belongs to Tenant A (Company 101)
        TenantContextDescriptor tenantADescriptor = TenantContextDescriptor.builder()
                .tenantId(101L)
                .tenantName("Tenant Alpha")
                .userId(10L)
                .userEmail("recruiter@alpha.com")
                .tenantRole(com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER)
                .globalAdmin(false)
                .explicitTenantRequest(true)
                .build();
        TenantContextHolder.setContext(tenantADescriptor);

        TestInMemoryCacheService testCache = new TestInMemoryCacheService();
        // Seed cached item owned by Tenant B (Company 202)
        testCache.set("hirr:tenant:t:202:candidate:secret:999:v1", "Confidential Salary Expectation", 300);

        CacheAsideService cacheAsideWithGuard = new CacheAsideService(
                testCache,
                observabilityMetrics,
                tenantGuard
        );
        AtomicBoolean loaderCalled = new AtomicBoolean(false);

        // Attempt by Tenant A to access Tenant B's cached resource must be rejected with ResourceNotFoundException
        assertThatThrownBy(() -> cacheAsideWithGuard.getOrLoadWithTenantGuard(
                "candidates",
                "hirr:tenant:t:202:candidate:secret:999:v1",
                Duration.ofMinutes(5),
                String.class,
                202L, // Resource owned by Tenant B
                "Candidate",
                999L,
                () -> {
                    loaderCalled.set(true);
                    return Optional.of("Should Not Leak");
                }
        )).isInstanceOf(ResourceNotFoundException.class);
        assertThat(loaderCalled).isFalse();
    }

    @Test
    @DisplayName("Module 14.4: Transaction-aware invalidation defers eviction until transaction commit")
    void testTransactionAwareInvalidationDeferredUntilCommit() {
        TestInMemoryCacheService testCache = new TestInMemoryCacheService();
        testCache.set(redisKeyService.getUserDashboardKey(505L), "Active Dashboard Payload", 300);

        CacheInvalidationService txAwareInvalidator = new CacheInvalidationService(
                testCache,
                redisKeyService,
                null,
                new org.springframework.beans.factory.support.StaticListableBeanFactory(
                        Map.of("failureTracker", failureTracker)
                ).getBeanProvider(InvalidationFailureTracker.class),
                new org.springframework.beans.factory.support.StaticListableBeanFactory(
                        Map.of("metrics", observabilityMetrics)
                ).getBeanProvider(RedisCacheObservabilityMetrics.class)
        );

        // Simulate active Spring transaction
        TransactionSynchronizationManager.initSynchronization();
        try {
            TransactionSynchronizationManager.setActualTransactionActive(true);

            // Execute invalidation within active transaction
            txAwareInvalidator.invalidateUserDashboard(505L);

            // Cache MUST STILL EXIST because transaction has not committed yet!
            assertThat(testCache.get(redisKeyService.getUserDashboardKey(505L), String.class))
                    .isPresent().contains("Active Dashboard Payload");

            // Now simulate successful transaction commit
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            // Post-commit: Cache has been evicted!
            assertThat(testCache.get(redisKeyService.getUserDashboardKey(505L), String.class))
                    .isEmpty();

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("Module 14.5: Transaction rollback does NOT execute cache eviction (rollback safety)")
    void testTransactionRollbackDoesNotInvalidateCache() {
        TestInMemoryCacheService testCache = new TestInMemoryCacheService();
        testCache.set(redisKeyService.getUserDashboardKey(606L), "Unmodified Dashboard Payload", 300);

        CacheInvalidationService txAwareInvalidator = new CacheInvalidationService(
                testCache,
                redisKeyService,
                null
        );

        TransactionSynchronizationManager.initSynchronization();
        try {
            TransactionSynchronizationManager.setActualTransactionActive(true);

            txAwareInvalidator.invalidateUserDashboard(606L);

            // Transaction rolls back: afterCommit is NOT called
            // Synchronization is cleared directly without commit callbacks

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        // Cache must remain intact because database transaction rolled back
        assertThat(testCache.get(redisKeyService.getUserDashboardKey(606L), String.class))
                .isPresent().contains("Unmodified Dashboard Payload");
    }

    @Test
    @DisplayName("Module 14.6: Invalidation failure is recorded in InvalidationFailureTracker without aborting caller")
    void testFailedRedisInvalidationIsRecordedInFailureTracker() {
        // Cache service that throws exception simulating Redis connectivity failure
        CacheService failingCache = mock(CacheService.class);
        doThrow(new RuntimeException("Redis connection refused"))
                .when(failingCache).delete(anyString());

        CacheInvalidationService invalidator = new CacheInvalidationService(
                failingCache,
                redisKeyService,
                null,
                new org.springframework.beans.factory.support.StaticListableBeanFactory(
                        Map.of("failureTracker", failureTracker)
                ).getBeanProvider(InvalidationFailureTracker.class),
                new org.springframework.beans.factory.support.StaticListableBeanFactory(
                        Map.of("metrics", observabilityMetrics)
                ).getBeanProvider(RedisCacheObservabilityMetrics.class)
        );

        // Immediate invalidation should catch error, log, and record in tracker without throwing to caller
        invalidator.invalidateUserDashboard(707L);

        assertThat(failureTracker.getTotalFailureCount()).isGreaterThanOrEqualTo(1);
        assertThat(failureTracker.getRecentFailures()).isNotEmpty();
        assertThat(failureTracker.getRecentFailures().get(0).getErrorMessage()).contains("Redis connection refused");
    }

    @Test
    @DisplayName("Module 14.7: Stale-write race protection suppresses outdated database snapshot")
    void testStaleWriteRacePreventionSuppressesOldSnapshot() {
        TestInMemoryCacheService testCache = new TestInMemoryCacheService();
        AtomicLong generationToken = new AtomicLong(1L);

        CacheAsideService protectedCacheAside = new CacheAsideService(
                testCache,
                observabilityMetrics,
                null
        );

        String cacheKey = "hirr:subscription:plan:catalog:all";

        // Request A reads when generation is 1
        // Simulating: concurrent Request B updates plan and bumps generation to 2 while Request A was reading DB
        Optional<String> result = protectedCacheAside.getOrLoadProtected(
                "subscription_plans",
                cacheKey,
                Duration.ofMinutes(10),
                String.class,
                generationToken::get,
                readToken -> {
                    // Concurrent write happens during database fetch:
                    generationToken.incrementAndGet(); // Bumps to 2
                    return Optional.of("Old Stale Plan Catalog");
                }
        );

        // Result returned from DB
        assertThat(result).contains("Old Stale Plan Catalog");

        // But Redis cache must NOT contain the stale data because generation bumped!
        assertThat(testCache.get(cacheKey, String.class)).isEmpty();
    }

    @Test
    @DisplayName("Module 14.8: Atomic counter increment Lua script guarantees atomic increment and TTL initialization")
    void testAtomicIncrementScriptEnsuresTtlInitialization() {
        StringRedisTemplate mockRedis = mock(StringRedisTemplate.class);
        RedisProperties props = new RedisProperties();
        props.setEnabled(true);

        when(mockRedis.execute(any(RedisScript.class), anyList(), anyString(), anyString()))
                .thenReturn(1L);

        RedisCacheService redisCacheService = new RedisCacheService(
                mock(org.springframework.beans.factory.ObjectProvider.class),
                new org.springframework.beans.factory.support.StaticListableBeanFactory(
                        Map.of("redis", mockRedis)
                ).getBeanProvider(StringRedisTemplate.class),
                props
        );

        Long counter = redisCacheService.increment("hirr:rate:login:127.0.0.1", 1, 60);

        assertThat(counter).isEqualTo(1L);
        // Verify Lua script execution with single round-trip
        verify(mockRedis, times(1)).execute(
                any(RedisScript.class),
                eq(Collections.singletonList("hirr:rate:login:127.0.0.1")),
                eq("1"),
                eq("60")
        );
    }

    @Test
    @DisplayName("Module 14.9: Atomic distributed lock release prevents deleting expired/stolen locks")
    void testAtomicDistributedLockAcquireAndSafeRelease() {
        StringRedisTemplate mockRedis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(mockRedis.opsForValue()).thenReturn(ops);

        // Lock acquisition succeeds
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(Boolean.TRUE);

        // Script release returns 1 (successful release)
        when(mockRedis.execute(any(RedisScript.class), anyList(), anyString())).thenReturn(1L);

        RedisProperties props = new RedisProperties();
        props.setEnabled(true);

        RedisLockService lockService = new RedisLockService(
                new org.springframework.beans.factory.support.StaticListableBeanFactory(
                        Map.of("redis", mockRedis)
                ).getBeanProvider(StringRedisTemplate.class),
                redisKeyService,
                props
        );

        try (RedisLockService.LockHandle handle = lockService.acquireLock("invoice", "INV-1001", 30)) {
            assertThat(handle).isNotNull();
        }

        // Verify atomic Lua script was used for unlock instead of non-atomic GET+DEL
        verify(mockRedis, times(1)).execute(
                any(RedisScript.class),
                eq(Collections.singletonList("hirr:lock:invoice:INV-1001")),
                anyString()
        );
    }

    @Test
    @DisplayName("Module 14.9: Distributed lock acquisition fails closed when Redis client is unavailable")
    void testDistributedLockFailsClosedWithoutRedisClient() {
        RedisProperties props = new RedisProperties();
        props.setEnabled(true);
        RedisLockService lockService = new RedisLockService(
                new org.springframework.beans.factory.support.StaticListableBeanFactory(Map.of())
                        .getBeanProvider(StringRedisTemplate.class),
                redisKeyService,
                props
        );

        assertThat(lockService.acquireLock("billing_job", "subscription-renewal", 30)).isNull();
    }

    @Test
    @DisplayName("Module 14.10: Cache observability metrics maintain strictly bounded dimensions")
    void testObservabilityMetricsEnforceLowCardinality() {
        MeterRegistry registry = observabilityMetrics.getMeterRegistry();

        observabilityMetrics.recordRequest("hirr_dashboard", "hit");
        observabilityMetrics.recordRequest("hirr_jobs", "miss");
        observabilityMetrics.recordInvalidation("hirr_jobs", "success");
        observabilityMetrics.recordStaleWriteSuppressed("hirr_subscription_plans");

        Counter hitCounter = registry.find(RedisCacheObservabilityMetrics.METRIC_CACHE_REQUESTS_TOTAL)
                .tag("cache", "hirr_dashboard")
                .tag("result", "hit")
                .counter();

        assertThat(hitCounter).isNotNull();
        assertThat(hitCounter.count()).isGreaterThanOrEqualTo(1.0);

        Counter staleCounter = registry.find(RedisCacheObservabilityMetrics.METRIC_CACHE_STALE_SUPPRESSED)
                .tag("cache", "hirr_subscription_plans")
                .counter();

        assertThat(staleCounter).isNotNull();
        assertThat(staleCounter.count()).isGreaterThanOrEqualTo(1.0);
    }

    // --- Helper In-Memory Cache Service for deterministic testing ---
    static class TestInMemoryCacheService implements CacheService {
        private final Map<String, Object> storage = new ConcurrentHashMap<>();

        @Override
        public boolean set(String key, Object value, long timeoutSeconds) {
            storage.put(key, value);
            return true;
        }

        @Override
        public boolean setString(String key, String value, long timeoutSeconds) {
            storage.put(key, value);
            return true;
        }

        @Override
        public <T> Optional<T> get(String key, Class<T> type) {
            Object val = storage.get(key);
            if (val != null && type.isInstance(val)) {
                return Optional.of(type.cast(val));
            }
            return Optional.empty();
        }

        @Override
        public Optional<String> getString(String key) {
            Object val = storage.get(key);
            return val != null ? Optional.of(val.toString()) : Optional.empty();
        }

        @Override
        public boolean delete(String key) {
            storage.remove(key);
            return true;
        }

        @Override
        public void deletePattern(String pattern) {
            String prefix = pattern.replace("*", "");
            storage.keySet().removeIf(k -> k.startsWith(prefix));
        }

        @Override
        public Long increment(String key, long delta, long ttlSeconds) {
            Object val = storage.get(key);
            long next = (val instanceof Number) ? ((Number) val).longValue() + delta : delta;
            storage.put(key, next);
            return next;
        }

        @Override
        public boolean hasKey(String key) {
            return storage.containsKey(key);
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
