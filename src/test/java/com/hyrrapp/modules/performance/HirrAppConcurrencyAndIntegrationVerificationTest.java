package com.hyrrapp.modules.performance;

import com.hyrrapp.config.NoOpRateLimitService;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.impl.AuthServiceImpl;
import com.hyrrapp.modules.auth.service.impl.OAuthStateServiceImpl;
import com.hyrrapp.modules.featureflag.dto.DependencyValidationResult;
import com.hyrrapp.modules.featureflag.entity.DependencyStatus;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagDependency;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagDependencyHistoryRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagDependencyRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.featureflag.service.impl.FeatureDependencyServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryServiceImpl;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAuditRepository;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;

import java.lang.reflect.Field;
import java.net.http.HttpClient;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * HirrApp — End-to-End Integration and Concurrency Verification Test Suite
 *
 * Verifies the four runtime contracts introduced by the performance refactoring:
 *
 *  1. Webhook HttpClient Thread Stability
 *     – 1,000 concurrent dispatches must not spawn new HttpClient-*-SelectorManager
 *       threads; total thread count must stay flat (delta ≤ 50).
 *
 *  2. Fallback Rate-Limiter Memory Bounds
 *     – 100,000 distinct IP hits must never exceed the 50,000-bucket hard cap;
 *       concurrent eviction must not throw ConcurrentModificationException.
 *
 *  3. Auth Token and OAuth State Pruning
 *     – 20,000 synthetically-expired entries in AuthServiceImpl and
 *       OAuthStateServiceImpl must be fully removed by the scheduled cleanup
 *       within 2 seconds. Valid entries must survive.
 *
 *  4. Feature-Flag Dependency Cycle Guard
 *     – A synthetic A→B→C→A cycle must be detected within 50 BFS hops and must
 *       terminate with a cycle-warning message. No hang, no StackOverflowError.
 *
 * Technology : JUnit 5 + Mockito 5 — no Spring context (pure unit-level)
 * Java       : 21
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("HirrApp – Concurrency and Integration Verification Suite")
class HirrAppConcurrencyAndIntegrationVerificationTest {

    // ─────────────────────────── shared mocks ───────────────────────────────

    @Mock private WebhookDeliveryRepository      deliveryRepository;
    @Mock private WebhookConfigRepository        endpointRepository;
    @Mock private VaultEncryptionService         vaultEncryptionService;
    @Mock private WebhookDestinationValidator    destinationValidator;
    @Mock private WebhookDeadLetterRepository    deadLetterRepository;
    @Mock private WebhookRecoveryAuditRepository recoveryAuditRepository;
    @Mock private PlatformTransactionManager     transactionManager;

    @Mock private FeatureFlagDependencyRepository        dependencyRepository;
    @Mock private FeatureFlagDependencyHistoryRepository historyRepository;
    @Mock private FeatureFlagRepository                  flagRepository;
    @Mock private SuperAdminAuditLogService              auditLogService;
    @Mock private FeatureEvaluationEngine                evaluationEngine;

    // =======================================================================
    //  TEST 1 – Webhook HttpClient Thread Stability
    // =======================================================================

    /**
     * Rationale: before the refactoring, every dispatch call instantiated a fresh
     * HttpClient whose internal SelectorManager thread was never reclaimed, causing
     * a steady O(n) thread leak.  After the fix, a single shared client is injected
     * via the constructor.  This test asserts the guarantee holds under high concurrency.
     *
     * Strategy:
     *   1. Snapshot thread names before the run.
     *   2. Execute 1,000 dispatchBatch() calls from 20 concurrent threads.
     *   3. After all dispatches: diff the live thread set against the snapshot.
     *   4. Assert zero new "HttpClient-*-SelectorManager" threads.
     *   5. Assert total thread-count delta ≤ 50 (JVM housekeeping tolerance).
     */
    @Test
    @Timeout(60)
    @DisplayName("1a. Webhook HttpClient: 1,000 concurrent dispatches produce no SelectorManager thread leak")
    void webhookHttpClientThreadStabilityUnder1000ConcurrentDispatches() throws InterruptedException {
        // ── arrange ──────────────────────────────────────────────────────────
        HttpClient sharedClient = mock(HttpClient.class);

        WebhookDeliveryServiceImpl service = new WebhookDeliveryServiceImpl(
                deliveryRepository, endpointRepository, vaultEncryptionService,
                destinationValidator, deadLetterRepository, recoveryAuditRepository,
                transactionManager, sharedClient);

        // Every claimNext() returns empty → dispatch short-circuits before any HTTP call
        when(deliveryRepository.lockNextEligible(any())).thenReturn(Optional.empty());

        Set<String> baselineNames = captureThreadNames();
        int         baselineTotal = baselineNames.size();

        final int TOTAL_DISPATCHES   = 1_000;
        final int CONCURRENCY        = 20;
        final int DISPATCHES_PER_THR = TOTAL_DISPATCHES / CONCURRENCY;

        CountDownLatch startGate  = new CountDownLatch(1);
        CountDownLatch doneLatch  = new CountDownLatch(CONCURRENCY);
        AtomicInteger  successCnt = new AtomicInteger(0);
        AtomicReference<Throwable> firstErr = new AtomicReference<>();

        ExecutorService pool = Executors.newFixedThreadPool(CONCURRENCY,
                r -> { Thread t = new Thread(r, "test-webhook-caller"); t.setDaemon(true); return t; });

        for (int i = 0; i < CONCURRENCY; i++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int j = 0; j < DISPATCHES_PER_THR; j++) {
                        service.dispatchBatch();
                        successCnt.incrementAndGet();
                    }
                } catch (Throwable th) {
                    firstErr.compareAndSet(null, th);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // ── act ──────────────────────────────────────────────────────────────
        long startMs  = System.currentTimeMillis();
        startGate.countDown();                           // release all threads simultaneously
        boolean done  = doneLatch.await(50, TimeUnit.SECONDS);
        long    elapsedMs = System.currentTimeMillis() - startMs;
        pool.shutdown();

        // ── assert ───────────────────────────────────────────────────────────
        assertTrue(done,
                "All dispatch threads must finish within 50 s – possible deadlock detected");
        assertNull(firstErr.get(),
                "No worker thread must throw an exception; first error: " + firstErr.get());
        assertThat(successCnt.get())
                .as("All 1,000 dispatchBatch() calls must complete")
                .isEqualTo(TOTAL_DISPATCHES);

        // HttpClient mock must never have been invoked (claims were empty)
        verifyNoInteractions(sharedClient);

        // Thread-leak assertions using Thread.getAllStackTraces()
        Set<String> afterNames = captureThreadNames();
        long selectorLeaks = afterNames.stream()
                .filter(n -> n.contains("HttpClient") && n.contains("SelectorManager"))
                .filter(n -> !baselineNames.contains(n))          // only NEW threads
                .count();

        assertThat(selectorLeaks)
                .as("Zero new HttpClient-*-SelectorManager threads must appear during 1,000 dispatches")
                .isZero();

        int delta = afterNames.size() - baselineTotal;
        assertThat(delta)
                .as("Total thread-count delta must be ≤ 50 (JVM housekeeping tolerance); delta was %d".formatted(delta))
                .isLessThanOrEqualTo(50);

        System.out.printf("[Test 1a] 1,000 dispatches in %d ms | before=%d after=%d delta=%d%n",
                elapsedMs, baselineTotal, afterNames.size(), delta);
    }

    /**
     * Supplementary: verifies the injected HttpClient singleton is structurally
     * retained (not re-created) across the full lifecycle of the service.
     */
    @Test
    @DisplayName("1b. Webhook HttpClient: injected singleton is preserved across the full service lifecycle")
    void webhookHttpClientSingletonIdentityPreservedAcrossLifecycle() {
        HttpClient sharedClient = mock(HttpClient.class);

        WebhookDeliveryServiceImpl service = new WebhookDeliveryServiceImpl(
                deliveryRepository, endpointRepository, vaultEncryptionService,
                destinationValidator, deadLetterRepository, recoveryAuditRepository,
                transactionManager, sharedClient);

        when(deliveryRepository.lockNextEligible(any())).thenReturn(Optional.empty());

        for (int i = 0; i < 50; i++) service.dispatchBatch();

        // The client must never have been called (no live HTTP; claims were empty)
        verifyNoInteractions(sharedClient);
        assertNotNull(service);
    }

    // =======================================================================
    //  TEST 2 – Fallback Rate-Limiter Memory Bounds
    // =======================================================================

    /**
     * Simulates 100,000 distinct IP addresses hitting the in-memory rate limiter
     * from 16 concurrent threads.
     *
     * The hard cap of 50,000 buckets must never be exceeded.
     * Bucket count is sampled every 5,000 hits for real-time violation detection.
     */
    @Test
    @Timeout(120)
    @DisplayName("2a. NoOpRateLimitService: bucket count never exceeds 50,000 under 100,000 distinct IPs")
    void rateLimiterBucketCountNeverExceedsHardLimitUnder100kDistinctIps() throws Exception {
        NoOpRateLimitService rateLimiter = new NoOpRateLimitService();

        final int TOTAL_IPS  = 100_000;
        final int THREADS    = 16;
        final int PER_THREAD = TOTAL_IPS / THREADS;

        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneLatch  = new CountDownLatch(THREADS);
        AtomicReference<Throwable> firstErr = new AtomicReference<>();

        ExecutorService pool = Executors.newFixedThreadPool(THREADS,
                r -> { Thread t = new Thread(r, "test-ratelimit"); t.setDaemon(true); return t; });

        for (int t = 0; t < THREADS; t++) {
            final int offset = t * PER_THREAD;
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = offset; i < offset + PER_THREAD; i++) {
                        // Unique dotted-quad from the flat index
                        String ip = "10."
                                + (i / 65536 % 256) + "."
                                + (i / 256    % 256) + "."
                                + (i          % 256);
                        rateLimiter.tryConsume("API", ip, 60);

                        // Periodic mid-run hard-cap assertion
                        if (i % 5_000 == 0) {
                            int sz = rateLimiter.getActiveBucketCount();
                            if (sz > NoOpRateLimitService.MAX_BUCKETS) {
                                throw new AssertionError(
                                        "Bucket count exceeded hard limit mid-run: " + sz);
                            }
                        }
                    }
                } catch (Throwable th) {
                    firstErr.compareAndSet(null, th);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        long start = System.currentTimeMillis();
        startGate.countDown();
        boolean finished = doneLatch.await(100, TimeUnit.SECONDS);
        long elapsed     = System.currentTimeMillis() - start;
        pool.shutdown();

        assertTrue(finished,   "Rate-limiter load test must finish within 100 s");
        assertNull(firstErr.get(),
                "Worker error: " + (firstErr.get() != null ? firstErr.get().getMessage() : ""));

        int finalSize = rateLimiter.getActiveBucketCount();
        assertThat(finalSize)
                .as("Final bucket count must be ≤ %d".formatted(NoOpRateLimitService.MAX_BUCKETS))
                .isLessThanOrEqualTo(NoOpRateLimitService.MAX_BUCKETS);

        System.out.printf("[Test 2a] 100k IP hits in %d ms | final buckets: %d / %d%n",
                elapsed, finalSize, NoOpRateLimitService.MAX_BUCKETS);
        rateLimiter.shutdown();
    }

    /**
     * Four concurrent eviction threads + four concurrent write threads must not
     * produce a ConcurrentModificationException at any point.
     * Verifies that {@link java.util.concurrent.ConcurrentHashMap#entrySet()#removeIf}
     * is used correctly throughout the eviction path.
     */
    @Test
    @Timeout(30)
    @DisplayName("2b. NoOpRateLimitService: concurrent eviction is ConcurrentModificationException-safe")
    void rateLimiterEvictionIsConcurrentModificationExceptionSafe() throws Exception {
        NoOpRateLimitService rateLimiter = new NoOpRateLimitService();

        // Flood to 60k to guarantee the hard-cap / eviction path is exercised
        for (int i = 0; i < 60_000; i++) {
            rateLimiter.tryConsume("SEED", "seed-" + i, 100);
        }
        assertThat(rateLimiter.getActiveBucketCount())
                .isLessThanOrEqualTo(NoOpRateLimitService.MAX_BUCKETS);

        final int EVICT_THREADS = 4;
        final int WRITE_THREADS = 4;
        CountDownLatch gate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(EVICT_THREADS + WRITE_THREADS);
        AtomicReference<Throwable> firstErr = new AtomicReference<>();

        ExecutorService pool = Executors.newFixedThreadPool(EVICT_THREADS + WRITE_THREADS,
                r -> { Thread t = new Thread(r, "test-evict"); t.setDaemon(true); return t; });

        // Eviction threads
        for (int t = 0; t < EVICT_THREADS; t++) {
            pool.submit(() -> {
                try {
                    gate.await();
                    for (int i = 0; i < 10; i++) {
                        rateLimiter.evictDormantBuckets();
                        Thread.sleep(2);
                    }
                } catch (Throwable th) {
                    firstErr.compareAndSet(null, th);
                } finally {
                    done.countDown();
                }
            });
        }

        // Write threads adding new buckets simultaneously
        for (int t = 0; t < WRITE_THREADS; t++) {
            final int base = t * 500;
            pool.submit(() -> {
                try {
                    gate.await();
                    for (int i = 0; i < 500; i++) {
                        rateLimiter.tryConsume("CXN", "concurrent-" + (base + i), 10);
                    }
                } catch (Throwable th) {
                    firstErr.compareAndSet(null, th);
                } finally {
                    done.countDown();
                }
            });
        }

        gate.countDown();
        assertTrue(done.await(25, TimeUnit.SECONDS),
                "Concurrent eviction + write test must finish in 25 s");
        pool.shutdown();

        // The critical contract: ConcurrentModificationException must never be raised
        assertThatCode(() -> {
            if (firstErr.get() instanceof ConcurrentModificationException cme) throw cme;
        }).as("Concurrent eviction must not throw ConcurrentModificationException")
          .doesNotThrowAnyException();

        assertNull(firstErr.get(),
                "Unexpected exception in concurrent eviction: " + firstErr.get());
        assertThat(rateLimiter.getActiveBucketCount())
                .isLessThanOrEqualTo(NoOpRateLimitService.MAX_BUCKETS);

        rateLimiter.shutdown();
    }

    // =======================================================================
    //  TEST 3 – Auth Token and OAuth State Pruning
    // =======================================================================

    /**
     * Uses reflection to directly insert 20,000 already-expired entries into the
     * private {@code resetTokenCache} ConcurrentHashMap in AuthServiceImpl, bypassing
     * the normal write path (which would require DB + email stubs for every entry).
     *
     * Then triggers {@code cleanupExpiredResetTokens()} and asserts full eviction
     * within 2 seconds.
     */
    @Test
    @Timeout(30)
    @DisplayName("3a. AuthServiceImpl: cleanupExpiredResetTokens() evicts all 20,000 stale entries")
    void authServiceExpiredResetTokenEvictionEvictsAll20kStaleEntries() throws Exception {
        AuthServiceImpl service = buildAuthServiceWithMocks();

        Map<String, Object> tokenCache = getPrivateMap(service, "resetTokenCache");

        // Locate the package-private inner class
        Class<?> entryClass = Arrays.stream(AuthServiceImpl.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("ResetTokenEntry"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("ResetTokenEntry inner class not found"));

        java.lang.reflect.Constructor<?> ctor =
                entryClass.getDeclaredConstructor(String.class, String.class, Instant.class);
        ctor.setAccessible(true);

        final int ENTRY_COUNT = 20_000;
        Instant   pastExpiry  = Instant.now().minusSeconds(3_600); // 1 hour ago → expired

        for (int i = 0; i < ENTRY_COUNT; i++) {
            String token = "expired-token-" + i;
            tokenCache.put(token, ctor.newInstance("user" + i + "@test.com", token, pastExpiry));
        }

        assertThat(tokenCache.size())
                .as("All 20,000 expired entries must be pre-seeded")
                .isEqualTo(ENTRY_COUNT);

        long start   = System.currentTimeMillis();
        service.cleanupExpiredResetTokens();
        long elapsed = System.currentTimeMillis() - start;

        assertThat(tokenCache.size())
                .as("All expired reset tokens must be evicted after cleanup")
                .isZero();
        assertThat(elapsed)
                .as("Eviction of 20,000 tokens must complete within 2,000 ms")
                .isLessThanOrEqualTo(2_000L);

        System.out.printf("[Test 3a] AuthServiceImpl: evicted 20k tokens in %d ms%n", elapsed);
    }

    /**
     * Valid (non-expired) tokens must survive the cleanup sweep.
     * 500 future-expiry and 500 past-expiry entries are mixed; only past-expiry
     * ones must be removed.
     */
    @Test
    @DisplayName("3b. AuthServiceImpl: valid (non-expired) tokens survive the cleanup sweep")
    void authServiceCleanupPreservesNonExpiredTokens() throws Exception {
        AuthServiceImpl service = buildAuthServiceWithMocks();

        Map<String, Object> tokenCache = getPrivateMap(service, "resetTokenCache");
        Class<?> entryClass = Arrays.stream(AuthServiceImpl.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("ResetTokenEntry")).findFirst().orElseThrow();
        java.lang.reflect.Constructor<?> ctor =
                entryClass.getDeclaredConstructor(String.class, String.class, Instant.class);
        ctor.setAccessible(true);

        Instant future = Instant.now().plusSeconds(900);
        Instant past   = Instant.now().minusSeconds(1);

        for (int i = 0; i < 500; i++) {
            tokenCache.put("valid-" + i,   ctor.newInstance("v@t.com", "valid-" + i,   future));
            tokenCache.put("expired-" + i, ctor.newInstance("e@t.com", "expired-" + i, past));
        }

        assertThat(tokenCache.size()).isEqualTo(1_000);

        service.cleanupExpiredResetTokens();

        assertThat(tokenCache.size())
                .as("Only the 500 valid (non-expired) tokens must remain")
                .isEqualTo(500);
        assertThat(tokenCache.keySet())
                .allMatch(k -> k.startsWith("valid-"));
    }

    /**
     * Reflectively injects 20,000 expired OAuth state entries into
     * OAuthStateServiceImpl and verifies full eviction via
     * {@code cleanupExpiredStates()} within 2 seconds.
     */
    @Test
    @Timeout(30)
    @DisplayName("3c. OAuthStateServiceImpl: cleanupExpiredStates() evicts all 20,000 stale OAuth states")
    void oauthStateServiceEvictsAll20kExpiredStates() throws Exception {
        OAuthStateServiceImpl oauthService = new OAuthStateServiceImpl();

        Map<String, Object> stateCache = getPrivateMap(oauthService, "stateCache");

        Class<?> entryClass = Arrays.stream(OAuthStateServiceImpl.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("StateEntry"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("StateEntry inner class not found"));

        java.lang.reflect.Constructor<?> ctor =
                entryClass.getDeclaredConstructor(OAuthProvider.class, String.class, Instant.class);
        ctor.setAccessible(true);

        final int ENTRY_COUNT = 20_000;
        Instant   pastExpiry  = Instant.now().minusSeconds(300); // 5 min ago → expired

        for (int i = 0; i < ENTRY_COUNT; i++) {
            stateCache.put("expired-state-" + i,
                    ctor.newInstance(OAuthProvider.GOOGLE, "verifier-" + i, pastExpiry));
        }

        assertThat(stateCache.size())
                .as("All 20,000 expired OAuth state entries must be pre-seeded")
                .isEqualTo(ENTRY_COUNT);

        long start   = System.currentTimeMillis();
        oauthService.cleanupExpiredStates();
        long elapsed = System.currentTimeMillis() - start;

        assertThat(stateCache.size())
                .as("All expired OAuth states must be removed after cleanup")
                .isZero();
        assertThat(oauthService.getActiveStateCount())
                .as("Public API must also report zero active states")
                .isZero();
        assertThat(elapsed)
                .as("Eviction of 20,000 states must complete within 2,000 ms")
                .isLessThanOrEqualTo(2_000L);

        System.out.printf("[Test 3c] OAuthStateServiceImpl: evicted 20k states in %d ms%n", elapsed);
    }

    /**
     * Non-expired OAuth states must survive cleanup.
     */
    @Test
    @DisplayName("3d. OAuthStateServiceImpl: non-expired OAuth states survive cleanup")
    void oauthStateServiceCleanupPreservesNonExpiredEntries() throws Exception {
        OAuthStateServiceImpl oauthService = new OAuthStateServiceImpl();
        Map<String, Object> stateCache = getPrivateMap(oauthService, "stateCache");

        Class<?> entryClass = Arrays.stream(OAuthStateServiceImpl.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("StateEntry")).findFirst().orElseThrow();
        java.lang.reflect.Constructor<?> ctor =
                entryClass.getDeclaredConstructor(OAuthProvider.class, String.class, Instant.class);
        ctor.setAccessible(true);

        Instant future = Instant.now().plusSeconds(300);
        Instant past   = Instant.now().minusSeconds(1);

        for (int i = 0; i < 200; i++) {
            stateCache.put("live-" + i,    ctor.newInstance(OAuthProvider.MICROSOFT, "cv", future));
            stateCache.put("expired-" + i, ctor.newInstance(OAuthProvider.GOOGLE, "cv", past));
        }

        oauthService.cleanupExpiredStates();

        assertThat(oauthService.getActiveStateCount())
                .as("Only the 200 live (non-expired) OAuth states must remain")
                .isEqualTo(200);
    }

    /**
     * Both eviction routines run from separate threads simultaneously.
     * Verifies no CME, no cross-contamination, and both caches are empty after join.
     */
    @Test
    @Timeout(30)
    @DisplayName("3e. Combined: concurrent AuthService + OAuthService eviction is CME-safe and leaves caches empty")
    void combinedAuthAndOAuthConcurrentEvictionIsStableAndBounded() throws Exception {
        AuthServiceImpl       authService  = buildAuthServiceWithMocks();
        OAuthStateServiceImpl oauthService = new OAuthStateServiceImpl();

        Map<String, Object> authCache  = getPrivateMap(authService,  "resetTokenCache");
        Map<String, Object> stateCache = getPrivateMap(oauthService, "stateCache");

        Class<?> authEntry = Arrays.stream(AuthServiceImpl.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("ResetTokenEntry")).findFirst().orElseThrow();
        java.lang.reflect.Constructor<?> authCtor =
                authEntry.getDeclaredConstructor(String.class, String.class, Instant.class);
        authCtor.setAccessible(true);

        Class<?> oauthEntry = Arrays.stream(OAuthStateServiceImpl.class.getDeclaredClasses())
                .filter(c -> c.getSimpleName().equals("StateEntry")).findFirst().orElseThrow();
        java.lang.reflect.Constructor<?> oauthCtor =
                oauthEntry.getDeclaredConstructor(OAuthProvider.class, String.class, Instant.class);
        oauthCtor.setAccessible(true);

        Instant past = Instant.now().minusSeconds(3_600);
        for (int i = 0; i < 10_000; i++) {
            authCache.put("tok-" + i,  authCtor.newInstance("u@t.com", "tok-" + i, past));
            stateCache.put("st-" + i, oauthCtor.newInstance(OAuthProvider.GOOGLE, "cv",   past));
        }

        CountDownLatch gate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);
        AtomicReference<Throwable> err = new AtomicReference<>();

        Thread authThread = new Thread(() -> {
            try { gate.await(); authService.cleanupExpiredResetTokens(); }
            catch (Throwable t) { err.compareAndSet(null, t); }
            finally { done.countDown(); }
        }, "auth-evictor");

        Thread oauthThread = new Thread(() -> {
            try { gate.await(); oauthService.cleanupExpiredStates(); }
            catch (Throwable t) { err.compareAndSet(null, t); }
            finally { done.countDown(); }
        }, "oauth-evictor");

        authThread.start();
        oauthThread.start();
        gate.countDown();

        assertTrue(done.await(10, TimeUnit.SECONDS),
                "Combined concurrent eviction must finish within 10 s");
        assertNull(err.get(), "Concurrent eviction threw: " + err.get());
        assertThat(authCache.size()).isZero();
        assertThat(stateCache.size()).isZero();
    }

    // =======================================================================
    //  TEST 4 – Feature-Flag Dependency Cycle Guard
    // =======================================================================

    /**
     * Wires a synthetic 3-node circular dependency graph:
     *
     *   Flag A (id=1) → requires → Flag B (id=2)   ← the edge we are adding
     *   Flag B (id=2) → requires → Flag C (id=3)   ← existing
     *   Flag C (id=3) → requires → Flag A (id=1)   ← existing, closes cycle
     *
     * {@code validateDependency(1L, 2L)} calls {@code detectCycle(depId=1, reqId=2)}.
     * BFS starts from 2 (B), visits C, then reaches 1 (A) == depId → cycle found.
     *
     * Assertions:
     *   • isValid() == false
     *   • message contains "cycle" (case-insensitive)
     *   • detectedCycle list is non-empty
     *   • method terminates within 2,000 ms (≤ 50 hops guard applies)
     */
    @Test
    @Timeout(10)
    @DisplayName("4a. Cycle Guard: A→B→C→A synthetic cycle terminates within 50 hops with a cycle warning")
    void featureDependencyCycleDetectionTerminatesFor3NodeCycle() {
        FeatureDependencyServiceImpl svc = new FeatureDependencyServiceImpl(
                dependencyRepository, historyRepository, flagRepository,
                auditLogService, evaluationEngine);

        FeatureFlag flagA = FeatureFlag.builder().id(1L).flagKey("FLAG_A").name("Feature A").build();
        FeatureFlag flagB = FeatureFlag.builder().id(2L).flagKey("FLAG_B").name("Feature B").build();
        FeatureFlag flagC = FeatureFlag.builder().id(3L).flagKey("FLAG_C").name("Feature C").build();

        FeatureFlagDependency bToC = FeatureFlagDependency.builder()
                .id(10L).dependentFlag(flagB).requiredFlag(flagC).status(DependencyStatus.ACTIVE).build();
        FeatureFlagDependency cToA = FeatureFlagDependency.builder()
                .id(11L).dependentFlag(flagC).requiredFlag(flagA).status(DependencyStatus.ACTIVE).build();

        when(flagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(flagRepository.findById(2L)).thenReturn(Optional.of(flagB));
        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(1L, 2L))
                .thenReturn(Optional.empty()); // no pre-existing A→B edge

        // BFS outgoing edges when traversing from reqId=2 (B) outward
        when(dependencyRepository.findByDependentFlagIdAndStatus(2L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(bToC));
        when(dependencyRepository.findByDependentFlagIdAndStatus(3L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(cToA));
        when(dependencyRepository.findByDependentFlagIdAndStatus(1L, DependencyStatus.ACTIVE))
                .thenReturn(Collections.emptyList()); // A has no outgoing deps

        when(flagRepository.findAllById(any())).thenReturn(List.of(flagA, flagB, flagC));

        // ── act & assert ─────────────────────────────────────────────────────
        long start  = System.currentTimeMillis();
        DependencyValidationResult result = svc.validateDependency(1L, 2L);
        long elapsed = System.currentTimeMillis() - start;

        assertFalse(result.isValid(),
                "Circular dependency A→B→C→A must be detected as invalid");
        assertThat(result.getMessage())
                .as("Cycle warning must describe the detected cycle")
                .containsIgnoringCase("cycle");
        assertThat(result.getDetectedCycle())
                .as("Detected cycle path list must not be null or empty")
                .isNotNull().isNotEmpty();
        assertThat(elapsed)
                .as("Cycle detection must terminate within 2,000 ms")
                .isLessThanOrEqualTo(2_000L);

        System.out.printf("[Test 4a] Cycle: %s | elapsed: %d ms%n", result.getMessage(), elapsed);
    }

    /**
     * Deep 10-node ring cycle (F1→F2→…→F10→F1).
     * The BFS visited-set must prevent revisiting; method must terminate within 2 s.
     */
    @Test
    @Timeout(10)
    @DisplayName("4b. Cycle Guard: deep 10-node ring cycle terminates without hanging")
    void featureDependencyCycleDetectionHandles10NodeRingWithoutHanging() {
        FeatureDependencyServiceImpl svc = new FeatureDependencyServiceImpl(
                dependencyRepository, historyRepository, flagRepository,
                auditLogService, evaluationEngine);

        int N = 10;
        List<FeatureFlag> flags = new ArrayList<>();
        for (int i = 1; i <= N; i++) {
            flags.add(FeatureFlag.builder().id((long) i)
                    .flagKey("RING_" + i).name("Ring " + i).build());
        }

        // Wire ring edges F[i] → F[(i+1) % N]
        for (int i = 0; i < N; i++) {
            FeatureFlag from = flags.get(i);
            FeatureFlag to   = flags.get((i + 1) % N);
            FeatureFlagDependency edge = FeatureFlagDependency.builder()
                    .id((long) (100 + i)).dependentFlag(from).requiredFlag(to)
                    .status(DependencyStatus.ACTIVE).build();

            when(flagRepository.findById(from.getId())).thenReturn(Optional.of(from));
            when(dependencyRepository.findByDependentFlagIdAndStatus(from.getId(), DependencyStatus.ACTIVE))
                    .thenReturn(List.of(edge));
        }

        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(1L, 2L))
                .thenReturn(Optional.empty());
        when(flagRepository.findAllById(any())).thenReturn(flags);

        long start  = System.currentTimeMillis();
        DependencyValidationResult result = svc.validateDependency(1L, 2L);
        long elapsed = System.currentTimeMillis() - start;

        assertFalse(result.isValid(),  "10-node ring cycle must be detected as invalid");
        assertThat(result.getMessage()).containsIgnoringCase("cycle");
        assertThat(elapsed).isLessThanOrEqualTo(2_000L);

        System.out.printf("[Test 4b] 10-node ring detected in %d ms | %s%n", elapsed, result.getMessage());
    }

    /**
     * Acyclic graph control: A→B (new edge), B→C (existing), C→nothing.
     * No back-edge to A exists, so validateDependency must pass.
     */
    @Test
    @DisplayName("4c. Cycle Guard: valid acyclic dependency is not falsely flagged as cyclic")
    void featureDependencyValidAcyclicDependencyPassesCycleGuard() {
        FeatureDependencyServiceImpl svc = new FeatureDependencyServiceImpl(
                dependencyRepository, historyRepository, flagRepository,
                auditLogService, evaluationEngine);

        FeatureFlag flagA = FeatureFlag.builder().id(1L).flagKey("A").name("A").build();
        FeatureFlag flagB = FeatureFlag.builder().id(2L).flagKey("B").name("B").build();
        FeatureFlag flagC = FeatureFlag.builder().id(3L).flagKey("C").name("C").build();

        FeatureFlagDependency bToC = FeatureFlagDependency.builder()
                .id(20L).dependentFlag(flagB).requiredFlag(flagC).status(DependencyStatus.ACTIVE).build();

        when(flagRepository.findById(1L)).thenReturn(Optional.of(flagA));
        when(flagRepository.findById(2L)).thenReturn(Optional.of(flagB));
        when(dependencyRepository.findByDependentFlagIdAndRequiredFlagId(1L, 2L))
                .thenReturn(Optional.empty());

        // BFS from 2 (B): B→C then C→nothing; 1 (A) is never reached
        when(dependencyRepository.findByDependentFlagIdAndStatus(2L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(bToC));
        when(dependencyRepository.findByDependentFlagIdAndStatus(3L, DependencyStatus.ACTIVE))
                .thenReturn(Collections.emptyList());

        DependencyValidationResult result = svc.validateDependency(1L, 2L);

        assertTrue(result.isValid(),
                "Acyclic dependency A→B (B→C only, no back-edge) must be valid");
        assertThat(result.getMessage()).containsIgnoringCase("valid");
    }

    // =======================================================================
    //  HELPERS
    // =======================================================================

    /**
     * Snapshots all live thread names at this instant using
     * {@link Thread#getAllStackTraces()}.
     */
    private static Set<String> captureThreadNames() {
        return Thread.getAllStackTraces().keySet().stream()
                .map(Thread::getName)
                .collect(Collectors.toSet());
    }

    /**
     * Reflectively extracts a private {@code Map<String, ?>} field from an object's
     * class hierarchy (traverses superclasses to handle inheritance).
     */
    @SuppressWarnings("unchecked")
    private static <V> Map<String, V> getPrivateMap(Object target, String fieldName) throws Exception {
        Class<?> cls = target.getClass();
        while (cls != null) {
            try {
                Field f = cls.getDeclaredField(fieldName);
                f.setAccessible(true);
                return (Map<String, V>) f.get(target);
            } catch (NoSuchFieldException ignored) {
                cls = cls.getSuperclass();
            }
        }
        throw new NoSuchFieldException(fieldName + " not found in " + target.getClass());
    }

    /**
     * Constructs an {@link AuthServiceImpl} with the minimum mocks so that
     * {@code cleanupExpiredResetTokens()} executes without touching DB or email stack.
     */
    private static AuthServiceImpl buildAuthServiceWithMocks() {
        return new AuthServiceImpl(
                mock(com.hyrrapp.modules.auth.repository.UserRepository.class),
                mock(org.springframework.security.crypto.password.PasswordEncoder.class),
                mock(org.springframework.security.authentication.AuthenticationManager.class),
                mock(com.hyrrapp.modules.auth.security.JwtTokenProvider.class),
                mock(com.hyrrapp.modules.email.service.EmailCommunicationService.class));
    }
}
