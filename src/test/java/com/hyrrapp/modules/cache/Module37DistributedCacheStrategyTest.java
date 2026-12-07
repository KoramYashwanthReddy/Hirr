package com.hyrrapp.modules.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.InvalidationFailureTracker;
import com.hyrrapp.config.redis.RedisCacheObservabilityMetrics;
import com.hyrrapp.modules.cache.distributed.controller.SuperAdminDistributedCacheController;
import com.hyrrapp.modules.cache.distributed.dto.*;
import com.hyrrapp.modules.cache.distributed.entity.DistributedCacheInvalidationEventEntity;
import com.hyrrapp.modules.cache.distributed.entity.DistributedCachePolicyEntity;
import com.hyrrapp.modules.cache.distributed.enums.CacheWorkloadType;
import com.hyrrapp.modules.cache.distributed.enums.InvalidationStatus;
import com.hyrrapp.modules.cache.distributed.repository.DistributedCacheInvalidationEventRepository;
import com.hyrrapp.modules.cache.distributed.repository.DistributedCachePolicyRepository;
import com.hyrrapp.modules.cache.distributed.service.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class Module37DistributedCacheStrategyTest {

    @Mock
    private DistributedCachePolicyRepository policyRepository;
    @Mock
    private DistributedCacheInvalidationEventRepository invalidationRepository;
    @Mock
    private CacheService cacheService;
    @Mock
    private Authentication authentication;

    private DistributedCachePolicyService policyService;
    private DistributedCacheManagerService cacheManagerService;
    private CrossServiceCacheInvalidationService invalidationService;
    private RedisOutagePolicyCoordinator outagePolicyCoordinator;
    private SuperAdminDistributedCacheController controller;

    private InvalidationFailureTracker failureTracker;
    private RedisCacheObservabilityMetrics metrics;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        failureTracker = new InvalidationFailureTracker();
        metrics = new RedisCacheObservabilityMetrics(new SimpleMeterRegistry());

        ObjectProvider<RedisCacheObservabilityMetrics> metricsProvider = mock(ObjectProvider.class);
        when(metricsProvider.getIfAvailable()).thenReturn(metrics);

        ObjectProvider<InvalidationFailureTracker> failureTrackerProvider = mock(ObjectProvider.class);
        when(failureTrackerProvider.getIfAvailable()).thenReturn(failureTracker);

        policyService = new DistributedCachePolicyServiceImpl(policyRepository);

        cacheManagerService = new DistributedCacheManagerServiceImpl(
                policyService,
                cacheService,
                metricsProvider,
                failureTrackerProvider,
                invalidationRepository,
                objectMapper
        );

        invalidationService = new CrossServiceCacheInvalidationServiceImpl(
                invalidationRepository,
                cacheService,
                failureTrackerProvider
        );

        outagePolicyCoordinator = new RedisOutagePolicyCoordinatorImpl(
                metricsProvider,
                failureTrackerProvider
        );

        controller = new SuperAdminDistributedCacheController(
                cacheManagerService,
                policyService,
                invalidationService,
                outagePolicyCoordinator
        );

        when(authentication.getName()).thenReturn("superadmin@hyrrapp.internal");
        when(cacheService.isAvailable()).thenReturn(true);
    }

    @Test
    @DisplayName("1. Standardized key generation with tenant scope conforms to architectural contract")
    void testStandardizedKeyGenerationWithTenantScope() {
        String key = cacheManagerService.buildKey("recruitment", "jobs", "v1", "org-42", "job-101");
        assertEquals("hirr:recruitment:jobs:v1:tenant:org-42:job-101", key);
    }

    @Test
    @DisplayName("2. Standardized key generation with null tenant scope falls back to global")
    void testStandardizedKeyGenerationGlobalScope() {
        String key = cacheManagerService.buildKey("billing", "plans", "v1", null, "catalog");
        assertEquals("hirr:billing:plans:v1:global:catalog", key);
    }

    @Test
    @DisplayName("3. Data classification blocks caching of keys containing credentials or secrets")
    void testDataClassificationRejectsProhibitedCredentials() {
        assertThrows(SecurityException.class, () -> {
            cacheManagerService.getOrLoad("hirr:auth:v1", "user-password-hash", "org-1", String.class, () -> Optional.of("hash123"));
        });

        assertThrows(SecurityException.class, () -> {
            cacheManagerService.getOrLoad("hirr:auth:v1", "secret-key", "org-1", String.class, () -> Optional.of("key123"));
        });
    }

    @Test
    @DisplayName("4. Cache-Aside read miss executes canonical DB loader and stores in Redis")
    void testCacheAsideReadMissLoadsFromCanonicalDatabase() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:recruitment:v1")
                .defaultTtlSeconds(300L)
                .maxTtlSeconds(1800L)
                .jitterRatio(new BigDecimal("0.15"))
                .status("ACTIVE")
                .tenantIsolated(true)
                .build()));

        when(cacheService.get(anyString(), eq(Object.class))).thenReturn(Optional.empty());

        AtomicInteger dbHits = new AtomicInteger(0);
        CacheReadResult<String> result = cacheManagerService.getOrLoad(
                "hirr:recruitment:v1",
                "job-999",
                "tenant-1",
                String.class,
                () -> {
                    dbHits.incrementAndGet();
                    return Optional.of("Software Engineer");
                }
        );

        assertTrue(result.isMiss());
        assertFalse(result.isHit());
        assertEquals("Software Engineer", result.getValue());
        assertEquals(1, dbHits.get());
        verify(cacheService, times(1)).set(eq("hirr:recruitment:v1:tenant:tenant-1:job-999"), eq("Software Engineer"), anyLong());
    }

    @Test
    @DisplayName("5. Cache-Aside read hit returns cached object without querying canonical DB")
    void testCacheAsideReadHitReturnsCachedValueWithoutDbCall() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:recruitment:v1")
                .defaultTtlSeconds(300L)
                .maxTtlSeconds(1800L)
                .jitterRatio(new BigDecimal("0.15"))
                .status("ACTIVE")
                .tenantIsolated(true)
                .build()));

        when(cacheService.get("hirr:recruitment:v1:tenant:tenant-1:job-999", Object.class))
                .thenReturn(Optional.of("Senior Architect"));

        AtomicInteger dbHits = new AtomicInteger(0);
        CacheReadResult<String> result = cacheManagerService.getOrLoad(
                "hirr:recruitment:v1",
                "job-999",
                "tenant-1",
                String.class,
                () -> {
                    dbHits.incrementAndGet();
                    return Optional.of("Database Data");
                }
        );

        assertTrue(result.isHit());
        assertFalse(result.isMiss());
        assertEquals("Senior Architect", result.getValue());
        assertEquals(0, dbHits.get());
    }

    @Test
    @DisplayName("6. Negative caching stores sentinel when entity is not found in canonical DB")
    void testNegativeCachingSentinelPreventsRepeatedDbProbes() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:recruitment:v1")
                .defaultTtlSeconds(300L)
                .maxTtlSeconds(1800L)
                .jitterRatio(new BigDecimal("0.15"))
                .allowNegativeCaching(true)
                .negativeTtlSeconds(60L)
                .status("ACTIVE")
                .tenantIsolated(true)
                .build()));

        when(cacheService.get(anyString(), eq(Object.class))).thenReturn(Optional.empty());

        CacheReadResult<String> result = cacheManagerService.getOrLoad(
                "hirr:recruitment:v1",
                "missing-job-404",
                "tenant-1",
                String.class,
                Optional::empty
        );

        assertTrue(result.isMiss());
        assertNull(result.getValue());
        verify(cacheService, times(1)).set(
                eq("hirr:recruitment:v1:tenant:tenant-1:missing-job-404"),
                eq("__HYRR_NEGATIVE_SENTINEL__"),
                eq(60L)
        );
    }

    @Test
    @DisplayName("7. Cache read hit on negative sentinel returns null immediately without DB query")
    void testNegativeCachingHitReturnsEmptyDirectly() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:recruitment:v1")
                .status("ACTIVE")
                .tenantIsolated(true)
                .build()));

        when(cacheService.get("hirr:recruitment:v1:tenant:tenant-1:missing-404", Object.class))
                .thenReturn(Optional.of("__HYRR_NEGATIVE_SENTINEL__"));

        AtomicInteger dbHits = new AtomicInteger(0);
        CacheReadResult<String> result = cacheManagerService.getOrLoad(
                "hirr:recruitment:v1",
                "missing-404",
                "tenant-1",
                String.class,
                () -> {
                    dbHits.incrementAndGet();
                    return Optional.of("Should Not Call");
                }
        );

        assertTrue(result.isHit());
        assertNull(result.getValue());
        assertEquals(0, dbHits.get());
    }

    @Test
    @DisplayName("8. Cache stampede protection coalesces concurrent requests into single DB query")
    void testCacheStampedeProtectionCoalescesConcurrentRequests() throws Exception {
        when(policyRepository.findById("hirr:search:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:search:v1")
                .defaultTtlSeconds(180L)
                .maxTtlSeconds(900L)
                .status("ACTIVE")
                .tenantIsolated(false)
                .build()));

        when(cacheService.get(anyString(), eq(Object.class))).thenReturn(Optional.empty());

        AtomicInteger dbQueries = new AtomicInteger(0);
        Supplier<Optional<String>> slowDbLoader = () -> {
            try {
                Thread.sleep(50);
            } catch (InterruptedException ignored) {}
            dbQueries.incrementAndGet();
            return Optional.of("Coalesced Search Result");
        };

        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(1);
        List<Future<CacheReadResult<String>>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                latch.await();
                return cacheManagerService.getOrLoad("hirr:search:v1", "hot-query", null, String.class, slowDbLoader);
            }));
        }

        latch.countDown();
        for (Future<CacheReadResult<String>> f : futures) {
            CacheReadResult<String> res = f.get(5, TimeUnit.SECONDS);
            assertEquals("Coalesced Search Result", res.getValue());
        }
        executor.shutdown();

        // Exactly one DB query executed due to coalescing
        assertEquals(1, dbQueries.get());
    }

    @Test
    @DisplayName("9. Read-After-Write detects stale cached version and reloads fresh DB state")
    void testReadAfterWriteStaleWriteSuppressionWithVersionMismatch() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:recruitment:v1")
                .status("ACTIVE")
                .tenantIsolated(true)
                .build()));

        // Cached version is 2
        DistributedCacheManagerServiceImpl.VersionedCacheWrapper cachedWrapper =
                new DistributedCacheManagerServiceImpl.VersionedCacheWrapper("Old Job Title", 2L, System.currentTimeMillis());

        when(cacheService.get(eq("hirr:recruitment:v1:tenant:tenant-1:job-55"), eq(Object.class)))
                .thenReturn(Optional.of(cachedWrapper));

        AtomicInteger dbCalls = new AtomicInteger(0);
        // Caller requires version 3 (e.g. immediately after a write)
        CacheReadResult<String> result = cacheManagerService.getOrLoadWithVersion(
                "hirr:recruitment:v1",
                "job-55",
                "tenant-1",
                3L,
                String.class,
                () -> {
                    dbCalls.incrementAndGet();
                    return Optional.of("Updated Job Title v3");
                }
        );

        // Stale hit was suppressed, DB was queried for fresh state
        assertTrue(result.isMiss());
        assertEquals("Updated Job Title v3", result.getValue());
        assertEquals(1, dbCalls.get());
        assertEquals(1, cacheManagerService.getDistributedCacheMetrics().getStaleWritesSuppressed());
    }

    @Test
    @DisplayName("10. Read-After-Write returns hit when cached version satisfies requirement")
    void testReadAfterWriteHitWithMatchingOrHigherVersion() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:recruitment:v1")
                .status("ACTIVE")
                .tenantIsolated(true)
                .build()));

        DistributedCacheManagerServiceImpl.VersionedCacheWrapper cachedWrapper =
                new DistributedCacheManagerServiceImpl.VersionedCacheWrapper("Fresh Job Title", 5L, System.currentTimeMillis());

        when(cacheService.get(eq("hirr:recruitment:v1:tenant:tenant-1:job-55"), eq(Object.class)))
                .thenReturn(Optional.of(cachedWrapper));

        AtomicInteger dbCalls = new AtomicInteger(0);
        CacheReadResult<String> result = cacheManagerService.getOrLoadWithVersion(
                "hirr:recruitment:v1",
                "job-55",
                "tenant-1",
                5L,
                String.class,
                () -> {
                    dbCalls.incrementAndGet();
                    return Optional.of("Should Not Call");
                }
        );

        assertTrue(result.isHit());
        assertEquals("Fresh Job Title", result.getValue());
        assertEquals(0, dbCalls.get());
    }

    @Test
    @DisplayName("11. Cross-service invalidation executes eviction and records completed status")
    void testTransactionAwareInvalidationExecution() {
        when(invalidationRepository.save(any(DistributedCacheInvalidationEventEntity.class)))
                .thenAnswer(inv -> {
                    DistributedCacheInvalidationEventEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(101L);
                    return e;
                });
        when(invalidationRepository.findById(101L)).thenReturn(Optional.of(
                DistributedCacheInvalidationEventEntity.builder()
                        .id(101L)
                        .invalidationId("inv-101")
                        .namespace("hirr:recruitment:v1")
                        .cacheKeyPattern("hirr:recruitment:v1:tenant:t1:*")
                        .status(InvalidationStatus.PENDING)
                        .build()
        ));

        CacheInvalidationRequest request = CacheInvalidationRequest.builder()
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("hirr:recruitment:v1:tenant:t1:*")
                .tenantId("t1")
                .reason("Job Published")
                .triggeredBy("admin")
                .build();

        CacheInvalidationEventDto result = invalidationService.triggerInvalidation(request);

        assertNotNull(result);
        assertEquals("hirr:recruitment:v1", result.getNamespace());
        verify(cacheService, times(1)).deletePattern("hirr:recruitment:v1:tenant:t1:*");
    }

    @Test
    @DisplayName("12. Monotonic version watermark suppresses out-of-order stale invalidation events")
    void testMonotonicVersionCheckSuppressesStaleOutOfOrderInvalidations() {
        DistributedCacheInvalidationEventEntity entityV2 = DistributedCacheInvalidationEventEntity.builder()
                .id(202L)
                .invalidationId("inv-v2")
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("hirr:recruitment:v1:tenant:t1:job-99")
                .resourceType("JOB")
                .resourceId("99")
                .resourceVersion(2L)
                .status(InvalidationStatus.PENDING)
                .build();

        when(invalidationRepository.findById(202L)).thenReturn(Optional.of(entityV2));

        // First process version 2
        invalidationService.processInvalidation(CacheInvalidationEventDto.builder()
                .id(202L)
                .invalidationId("inv-v2")
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("hirr:recruitment:v1:tenant:t1:job-99")
                .resourceType("JOB")
                .resourceId("99")
                .resourceVersion(2L)
                .build());

        // Now an out-of-order event arrives with version 1
        DistributedCacheInvalidationEventEntity entityV1 = DistributedCacheInvalidationEventEntity.builder()
                .id(201L)
                .invalidationId("inv-v1")
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("hirr:recruitment:v1:tenant:t1:job-99")
                .resourceType("JOB")
                .resourceId("99")
                .resourceVersion(1L)
                .status(InvalidationStatus.PENDING)
                .build();

        when(invalidationRepository.findById(201L)).thenReturn(Optional.of(entityV1));

        invalidationService.processInvalidation(CacheInvalidationEventDto.builder()
                .id(201L)
                .invalidationId("inv-v1")
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("hirr:recruitment:v1:tenant:t1:job-99")
                .resourceType("JOB")
                .resourceId("99")
                .resourceVersion(1L)
                .build());

        // Verify entityV1 was suppressed
        verify(invalidationRepository, atLeastOnce()).save(argThat(e ->
                e.getId() != null && e.getId().equals(201L) && e.getStatus() == InvalidationStatus.SUPPRESSED
        ));
    }

    @Test
    @DisplayName("13. Targeted eviction enforces mandatory justification and allowlisted namespace")
    void testTargetedEvictionEnforcesAllowlistAndMandatoryJustification() {
        TargetedEvictionRequest blankReasonReq = TargetedEvictionRequest.builder()
                .namespace("hirr:recruitment:v1")
                .reason("") // invalid
                .build();

        assertThrows(IllegalArgumentException.class, () -> cacheManagerService.evictTargeted(blankReasonReq));

        when(policyRepository.findById("unknown:namespace")).thenReturn(Optional.empty());
        TargetedEvictionRequest unknownNsReq = TargetedEvictionRequest.builder()
                .namespace("unknown:namespace")
                .reason("Legitimate administrative eviction")
                .build();

        assertThrows(IllegalArgumentException.class, () -> cacheManagerService.evictTargeted(unknownNsReq));
    }

    @Test
    @DisplayName("14. Targeted eviction restricts unrestricted global wildcards to namespace scope")
    void testTargetedEvictionPreventsUnrestrictedGlobalFlush() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:recruitment:v1")
                .evictionEligible(true)
                .status("ACTIVE")
                .build()));

        TargetedEvictionRequest wildcardReq = TargetedEvictionRequest.builder()
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("*") // attempted unrestricted flush!
                .reason("Clearing recruitment cache")
                .actorEmail("superadmin@hyrrapp.internal")
                .dryRun(false)
                .build();

        boolean result = cacheManagerService.evictTargeted(wildcardReq);
        assertTrue(result);
        // Prohibits '*', rewrites safely to namespace prefix 'hirr:recruitment:v1:*'
        verify(cacheService, times(1)).deletePattern("hirr:recruitment:v1:*");
    }

    @Test
    @DisplayName("15. Targeted eviction with dryRun flag verifies permissions without deleting keys")
    void testTargetedEvictionDryRunDoesNotEvict() {
        when(policyRepository.findById("hirr:billing:v1")).thenReturn(Optional.of(DistributedCachePolicyEntity.builder()
                .namespace("hirr:billing:v1")
                .evictionEligible(true)
                .status("ACTIVE")
                .build()));

        TargetedEvictionRequest dryRunReq = TargetedEvictionRequest.builder()
                .namespace("hirr:billing:v1")
                .cacheKeyPattern("hirr:billing:v1:tenant:t1:*")
                .reason("Pre-flight validation test")
                .dryRun(true)
                .build();

        boolean result = cacheManagerService.evictTargeted(dryRunReq);
        assertTrue(result);
        verify(cacheService, never()).deletePattern(anyString());
    }

    @Test
    @DisplayName("16. Redis outage triggers graceful DB fallback for PERFORMANCE_CACHE workload")
    void testRedisOutageGracefulFallbackForPerformanceCache() {
        Supplier<Optional<String>> failingRedis = () -> {
            throw new RuntimeException("Redis connection timed out (port 6379)");
        };
        Supplier<Optional<String>> dbFallback = () -> Optional.of("Canonical Postgres Data");

        Optional<String> outcome = outagePolicyCoordinator.executeWithOutagePolicy(
                CacheWorkloadType.PERFORMANCE_CACHE,
                "job-101",
                failingRedis,
                dbFallback
        );

        assertTrue(outcome.isPresent());
        assertEquals("Canonical Postgres Data", outcome.get());
        assertEquals(1, failureTracker.getTotalFailureCount());
    }

    @Test
    @DisplayName("17. Redis outage triggers fail-closed SecurityException for SESSION_AUTH workload")
    void testRedisOutageFailClosedForSessionAuthentication() {
        Supplier<Optional<Boolean>> failingRedis = () -> {
            throw new RuntimeException("Redis unreachable");
        };

        assertThrows(SecurityException.class, () -> {
            outagePolicyCoordinator.executeWithOutagePolicy(
                    CacheWorkloadType.SESSION_AUTH,
                    "jwt-token-hash-xyz",
                    failingRedis,
                    () -> Optional.of(true)
            );
        });
    }

    @Test
    @DisplayName("18. Redis outage policies summary provides non-AI deterministic strategy matrix")
    void testRedisOutagePoliciesMatrixSummary() {
        Map<String, String> summary = outagePolicyCoordinator.getOutagePoliciesSummary();
        assertNotNull(summary);
        assertEquals(5, summary.size());
        assertTrue(summary.containsKey("PERFORMANCE_CACHE"));
        assertTrue(summary.containsKey("RATE_LIMITER"));
        assertTrue(summary.containsKey("DISTRIBUTED_LOCK"));
        assertTrue(summary.containsKey("IDEMPOTENCY_COORDINATION"));
        assertTrue(summary.containsKey("SESSION_AUTH"));
        assertTrue(summary.get("RATE_LIMITER").contains("BOUNDED_LOCAL_FALLBACK"));
    }

    @Test
    @DisplayName("19. Failed invalidation event can be retried and marked COMPLETED")
    void testFailedInvalidationRecordingAndRetry() {
        DistributedCacheInvalidationEventEntity failedEntity = DistributedCacheInvalidationEventEntity.builder()
                .id(501L)
                .invalidationId("inv-fail-501")
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("hirr:recruitment:v1:tenant:t5:*")
                .status(InvalidationStatus.FAILED)
                .retryCount(1)
                .errorMessage("Initial timeout")
                .createdAt(LocalDateTime.now())
                .build();

        when(invalidationRepository.findById(501L)).thenReturn(Optional.of(failedEntity));
        when(invalidationRepository.save(any(DistributedCacheInvalidationEventEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CacheInvalidationEventDto retried = invalidationService.retryInvalidation(501L);

        assertEquals(InvalidationStatus.COMPLETED, retried.getStatus());
        assertEquals(2, retried.getRetryCount());
        assertNull(retried.getErrorMessage());
        verify(cacheService, times(1)).deletePattern("hirr:recruitment:v1:tenant:t5:*");
    }

    @Test
    @DisplayName("20. Super Admin Distributed Cache Controller exposes secure management endpoints")
    void testSuperAdminControllerEndpoints() {
        when(policyRepository.findAll()).thenReturn(List.of(
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:recruitment:v1")
                        .serviceName("recruitment-service")
                        .domain("recruitment")
                        .canonicalSource("postgres:jobs")
                        .defaultTtlSeconds(300L)
                        .maxTtlSeconds(1800L)
                        .jitterRatio(new BigDecimal("0.15"))
                        .status("ACTIVE")
                        .tenantIsolated(true)
                        .evictionEligible(true)
                        .build()
        ));
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:recruitment:v1")
                        .serviceName("recruitment-service")
                        .domain("recruitment")
                        .canonicalSource("postgres:jobs")
                        .defaultTtlSeconds(300L)
                        .maxTtlSeconds(1800L)
                        .jitterRatio(new BigDecimal("0.15"))
                        .status("ACTIVE")
                        .tenantIsolated(true)
                        .evictionEligible(true)
                        .build()
        ));
        when(policyRepository.save(any(DistributedCachePolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. GET /metrics
        ResponseEntity<DistributedCacheMetricsDto> metricsResp = controller.getMetrics();
        assertEquals(200, metricsResp.getStatusCode().value());
        assertNotNull(metricsResp.getBody());

        // 2. GET /policies
        ResponseEntity<List<DistributedCachePolicyDto>> policiesResp = controller.getPolicies();
        assertEquals(200, policiesResp.getStatusCode().value());
        assertEquals(1, policiesResp.getBody().size());

        // 3. POST /evict
        TargetedEvictionRequest evictReq = TargetedEvictionRequest.builder()
                .namespace("hirr:recruitment:v1")
                .cacheKeyPattern("hirr:recruitment:v1:tenant:t1:*")
                .reason("Super Admin clear")
                .dryRun(false)
                .build();
        ResponseEntity<Map<String, Object>> evictResp = controller.evictTargeted(evictReq, authentication);
        assertEquals(200, evictResp.getStatusCode().value());
        assertEquals("SUCCESS", evictResp.getBody().get("status"));

        // 4. POST /policies/{namespace}/status
        ResponseEntity<DistributedCachePolicyDto> statusResp = controller.updatePolicyStatus("hirr:recruitment:v1", "DISABLED");
        assertEquals(200, statusResp.getStatusCode().value());
        assertEquals("DISABLED", statusResp.getBody().getStatus());

        // 5. GET /outage-policies
        ResponseEntity<Map<String, String>> outageResp = controller.getOutagePolicies();
        assertEquals(200, outageResp.getStatusCode().value());
        assertEquals(5, outageResp.getBody().size());
    }
    @Test
    void tenantIsolatedPolicyDoesNotReadSharedKeyWithoutTenant() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(
                DistributedCachePolicyEntity.builder().namespace("hirr:recruitment:v1")
                        .status("ACTIVE").tenantIsolated(true).build()));
        CacheReadResult<String> result = cacheManagerService.getOrLoad(
                "hirr:recruitment:v1", "job-55", null, String.class,
                () -> Optional.of("authoritative"));
        assertEquals("authoritative", result.getValue());
        assertFalse(result.isHit());
        verify(cacheService, never()).get(anyString(), any());
    }

    @Test
    void versionedReadRejectsUnversionedCachedValue() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(
                DistributedCachePolicyEntity.builder().namespace("hirr:recruitment:v1")
                        .status("ACTIVE").tenantIsolated(true).build()));
        when(cacheService.get("hirr:recruitment:v1:tenant:t1:job-55", Object.class))
                .thenReturn(Optional.of("unversioned-stale"));
        CacheReadResult<String> result = cacheManagerService.getOrLoadWithVersion(
                "hirr:recruitment:v1", "job-55", "t1", 3L, String.class,
                () -> Optional.of("authoritative-v3"));
        assertTrue(result.isMiss());
        assertEquals("authoritative-v3", result.getValue());
        assertEquals(1, cacheManagerService.getDistributedCacheMetrics().getStaleWritesSuppressed());
    }

    @Test
    void disabledRedisIsReportedUnavailableAndEvictionDoesNotClaimSuccess() {
        when(cacheService.isAvailable()).thenReturn(false);
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(
                DistributedCachePolicyEntity.builder().namespace("hirr:recruitment:v1")
                        .status("ACTIVE").evictionEligible(true).build()));
        assertFalse(cacheManagerService.isRedisAvailable());
        assertFalse(cacheManagerService.evictTargeted(TargetedEvictionRequest.builder()
                .namespace("hirr:recruitment:v1").tenantId("t1")
                .reason("Operator requested eviction").build()));
        verify(cacheService, never()).deletePattern(anyString());
    }

    @Test
    void tenantIdentifierCannotInjectWildcardIntoTargetedEviction() {
        when(policyRepository.findById("hirr:recruitment:v1")).thenReturn(Optional.of(
                DistributedCachePolicyEntity.builder().namespace("hirr:recruitment:v1")
                        .status("ACTIVE").evictionEligible(true).build()));
        assertThrows(IllegalArgumentException.class, () -> cacheManagerService.evictTargeted(
                TargetedEvictionRequest.builder().namespace("hirr:recruitment:v1")
                        .tenantId("t1:*").reason("Operator requested eviction").build()));
        verify(cacheService, never()).deletePattern(anyString());
    }
}
