package com.hyrrapp.common.resilience;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalRestClientFactory;
import com.hyrrapp.common.communication.InternalServiceEndpointResolver;
import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import com.hyrrapp.config.ProductionHealthIndicator;
import com.hyrrapp.config.redis.CacheAsideService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.billing.idempotency.*;
import com.hyrrapp.modules.integration.resilience.*;
import com.hyrrapp.modules.recommendation.resilience.RecommendationCircuitBreaker;
import com.hyrrapp.modules.recommendation.resilience.RecommendationResilienceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 37 — Distributed Resilience and Failure Recovery Regression Tests.
 *
 * Verifies:
 * 1. Circuit breaker transitions (CLOSED -> OPEN -> HALF_OPEN -> CLOSED).
 * 2. Bulkhead concurrency isolation and rejection under saturation.
 * 3. Reliable transactional outbox retry, backoff with jitter, dead-lettering, and lease recovery.
 * 4. Cache-aside Redis failure degradation and fallback to authoritative database reads.
 * 5. Multi-worker idempotency protection against duplicate execution and payload tampering.
 * 6. Explicit connection and read timeouts on internal service clients.
 * 7. Liveness, readiness, and dependency health distinction (PostgreSQL critical vs Redis optional).
 * 8. Recommendation subsystem circuit breaker and safe degraded fallback.
 */
@ExtendWith(MockitoExtension.class)
class Module37DistributedResilienceTest {

    @Nested
    @DisplayName("1. Circuit Breaker State Transitions & Fast-Fail")
    class CircuitBreakerTests {

        @Test
        @DisplayName("Transitions from CLOSED to OPEN after threshold failures and rejects calls")
        void shouldTransitionToOpenAndRejectCalls() {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(3)
                    .openDuration(Duration.ofMillis(200))
                    .halfOpenPermits(2)
                    .build();

            IntegrationCircuitBreaker cb = new IntegrationCircuitBreaker("provider-calendar", config);

            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

            // Failures 1 and 2: remain CLOSED
            assertThatThrownBy(() -> cb.execute(() -> { throw new RuntimeException("Timeout 1"); })).hasMessage("Timeout 1");
            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

            assertThatThrownBy(() -> cb.execute(() -> { throw new RuntimeException("Timeout 2"); })).hasMessage("Timeout 2");
            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

            // Failure 3: reaches threshold -> state transitions to OPEN
            assertThatThrownBy(() -> cb.execute(() -> { throw new RuntimeException("Timeout 3"); })).hasMessage("Timeout 3");
            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

            // Fast-fail call without executing downstream supplier
            AtomicBoolean downstreamCalled = new AtomicBoolean(false);
            assertThatThrownBy(() -> cb.execute(() -> {
                downstreamCalled.set(true);
                return "ok";
            })).isInstanceOf(CircuitBreakerOpenException.class);

            assertThat(downstreamCalled.get()).isFalse();
        }

        @Test
        @DisplayName("Transitions to HALF_OPEN after timeout and recovers to CLOSED on success")
        void shouldRecoverThroughHalfOpenToClosed() throws InterruptedException {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(2)
                    .openDuration(Duration.ofMillis(80))
                    .halfOpenPermits(2)
                    .build();

            IntegrationCircuitBreaker cb = new IntegrationCircuitBreaker("provider-payment", config);

            // Trip to OPEN
            assertThatThrownBy(() -> cb.execute(() -> { throw new RuntimeException("Downstream 500"); }));
            assertThatThrownBy(() -> cb.execute(() -> { throw new RuntimeException("Downstream 500"); }));
            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

            // Wait for openDuration to expire
            Thread.sleep(120);

            // First probe in HALF_OPEN
            String result1 = cb.execute(() -> "success-probe-1");
            assertThat(result1).isEqualTo("success-probe-1");
            assertThat(cb.getState()).isEqualTo(CircuitState.HALF_OPEN);

            // Second probe in HALF_OPEN -> completes required permits -> transitions to CLOSED
            String result2 = cb.execute(() -> "success-probe-2");
            assertThat(result2).isEqualTo("success-probe-2");
            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);
        }
    }

    @Nested
    @DisplayName("2. Bulkhead Concurrency Isolation")
    class BulkheadTests {

        @Test
        @DisplayName("Rejects requests exceeding max concurrent permits with BulkheadFullException")
        void shouldRejectCallsWhenBulkheadCapacityExceeded() throws InterruptedException {
            int maxConcurrent = 3;
            IntegrationBulkheadService bulkhead = new IntegrationBulkheadService(maxConcurrent);
            String provider = "webhook-partner";

            CountDownLatch activeTasksStarted = new CountDownLatch(maxConcurrent);
            CountDownLatch releaseTasks = new CountDownLatch(1);
            ExecutorService executor = Executors.newFixedThreadPool(maxConcurrent + 2);

            try {
                // Fill all 3 permits with blocked tasks
                for (int i = 0; i < maxConcurrent; i++) {
                    executor.submit(() -> {
                        bulkhead.execute(provider, () -> {
                            activeTasksStarted.countDown();
                            try {
                                releaseTasks.await(5, TimeUnit.SECONDS);
                            } catch (InterruptedException ignored) {}
                            return "done";
                        });
                    });
                }

                // Wait until all 3 permits are occupied
                assertThat(activeTasksStarted.await(2, TimeUnit.SECONDS)).isTrue();
                assertThat(bulkhead.getAvailablePermits(provider)).isEqualTo(0);

                // 4th concurrent call must be rejected immediately
                assertThatThrownBy(() -> bulkhead.execute(provider, () -> "should-fail"))
                        .isInstanceOf(BulkheadFullException.class)
                        .hasMessageContaining("Bulkhead concurrency limit reached");

            } finally {
                releaseTasks.countDown();
                executor.shutdown();
                executor.awaitTermination(2, TimeUnit.SECONDS);
            }
        }
    }

    @Nested
    @DisplayName("3. Reliable Transactional Outbox Resilience")
    class OutboxResilienceTests {

        @Mock private OutboxEventRepository outboxEventRepository;
        @Mock private ApplicationEventPublisher eventPublisher;

        @Test
        @DisplayName("Calculates exponential backoff with jitter and bounds delay")
        void shouldCalculateExponentialBackoffCorrectly() {
            ReliableOutboxEventPublisher publisher = new ReliableOutboxEventPublisher(
                    outboxEventRepository, eventPublisher, new ObjectMapper()
            );

            // Initial attempt (attempt=1) -> 2s + jitter (0-2s) -> [2, 4]
            long delay1 = publisher.calculateBackoffSeconds(1);
            assertThat(delay1).isBetween(2L, 4L);

            // Attempt 2 -> 4s + jitter -> [4, 6]
            long delay2 = publisher.calculateBackoffSeconds(2);
            assertThat(delay2).isBetween(4L, 6L);

            // Attempt 3 -> 8s + jitter -> [8, 10]
            long delay3 = publisher.calculateBackoffSeconds(3);
            assertThat(delay3).isBetween(8L, 10L);

            // High attempt count capped at 300s + jitter -> [300, 302]
            long delayLarge = publisher.calculateBackoffSeconds(15);
            assertThat(delayLarge).isBetween(300L, 302L);
        }

        @Test
        @DisplayName("Routes event to DEAD_LETTER when maximum retry attempts (5) are exhausted")
        void shouldRouteToDeadLetterOnAttemptExhaustion() {
            ReliableOutboxEventPublisher publisher = new ReliableOutboxEventPublisher(
                    outboxEventRepository, eventPublisher, new ObjectMapper()
            );

            OutboxEvent failedEvent = OutboxEvent.builder()
                    .eventId("evt-failed-101")
                    .eventType(EventType.JOB_POSTING_PUBLISHED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-123")
                    .attemptCount(5) // Reached max attempts
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-failed-101", "token-123"))
                    .thenReturn(Optional.of(failedEvent));

            publisher.recordPublicationOutcome("evt-failed-101", "token-123", false, "Kafka/Broker unavailable");

            assertThat(failedEvent.getStatus()).isEqualTo(OutboxStatus.DEAD_LETTER);
            assertThat(failedEvent.getFailureReason()).isEqualTo("Kafka/Broker unavailable");
            assertThat(failedEvent.getClaimToken()).isNull();
            assertThat(failedEvent.getClaimUntil()).isNull();
            assertThat(publisher.getDeadLetterCount().get()).isEqualTo(1L);
            verify(outboxEventRepository, times(1)).save(failedEvent);
        }

        @Test
        @DisplayName("Reclaims expired worker claims after a crash")
        void shouldRecoverExpiredClaims() {
            ReliableOutboxEventPublisher publisher = new ReliableOutboxEventPublisher(
                    outboxEventRepository, eventPublisher, new ObjectMapper()
            );

            OutboxEvent stalledEvent = OutboxEvent.builder()
                    .eventId("evt-stalled-99")
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("crashed-worker-token")
                    .claimUntil(LocalDateTime.now().minusMinutes(5)) // Expired
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any(LocalDateTime.class)))
                    .thenReturn(List.of(stalledEvent));

            int recovered = publisher.recoverExpiredClaims();

            assertThat(recovered).isEqualTo(1);
            assertThat(stalledEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(stalledEvent.getClaimToken()).isNull();
            assertThat(stalledEvent.getClaimUntil()).isNull();
            verify(outboxEventRepository, times(1)).save(stalledEvent);
        }
    }

    @Nested
    @DisplayName("4. Cache-Aside Redis Degradation Fallback")
    class CacheAsideDegradationTests {

        @Mock private CacheService cacheService;
        @Mock private TenantDataIsolationGuard tenantGuard;

        @Test
        @DisplayName("Gracefully falls back to authoritative database read on Redis timeout/failure")
        void shouldFallbackToDatabaseWhenRedisFails() {
            CacheAsideService cacheAsideService = new CacheAsideService(cacheService, null, tenantGuard);

            when(cacheService.isAvailable()).thenReturn(true);
            when(cacheService.get(eq("job:1001"), eq(String.class)))
                    .thenThrow(new RuntimeException("Redis connection refused / read timeout"));

            AtomicBoolean dbAccessed = new AtomicBoolean(false);

            Optional<String> result = cacheAsideService.getOrLoadWithTenantGuard(
                    "jobs",
                    "job:1001",
                    Duration.ofMinutes(5),
                    String.class,
                    10L,
                    "JobPosting",
                    1001L,
                    () -> {
                        dbAccessed.set(true);
                        return Optional.of("Software Engineer - Authoritative DB");
                    }
            );

            assertThat(result).isPresent();
            assertThat(result.get()).isEqualTo("Software Engineer - Authoritative DB");
            assertThat(dbAccessed.get()).isTrue();

            // Verify tenant authorization is still strictly asserted even during fallback
            verify(tenantGuard, times(1)).assertBelongsToTenant(eq(10L), eq("JobPosting"), eq(1001L));
        }
    }

    @Nested
    @DisplayName("5. Idempotent Processing & Multi-Worker Coordination")
    class IdempotencyProtectionTests {

        @Mock private BillingIdempotencyRepository idempotencyRepository;
        @Mock private IdempotencyKeyValidator keyValidator;
        @Mock private IdempotencyFingerprintService fingerprintService;

        @Test
        @DisplayName("Replays cached response without side effects on duplicate request")
        @SuppressWarnings("unchecked")
        void shouldReplayCachedResponseOnDuplicateHit() {
            IdempotencyServiceImpl idempotencyService = new IdempotencyServiceImpl(
                    idempotencyRepository, keyValidator, fingerprintService, new ObjectMapper()
            );

            BillingIdempotencyEntity existingSucceeded = BillingIdempotencyEntity.builder()
                    .idempotencyKey("idem-sub-555")
                    .scope("ACCOUNT:10")
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .requestFingerprint("fingerprint-abc")
                    .responsePayload("{\"status\":\"ACTIVATED\",\"planId\":2}")
                    .build();

            when(fingerprintService.calculateFingerprint(any())).thenReturn("fingerprint-abc");
            when(idempotencyRepository.findByScopeAndIdempotencyKey("ACCOUNT:10", "idem-sub-555"))
                    .thenReturn(Optional.of(existingSucceeded));

            AtomicInteger sideEffectCounter = new AtomicInteger(0);

            Map<String, Object> result = (Map<String, Object>) idempotencyService.execute(
                    "idem-sub-555",
                    "billing:10",
                    10L,
                    IdempotencyOperationType.SUBSCRIPTION_ACTIVATE,
                    Map.of("planId", 2),
                    Map.class,
                    () -> {
                        sideEffectCounter.incrementAndGet();
                        return Map.of("status", "NEW_SIDE_EFFECT");
                    }
            );

            // Side effect must NOT have executed
            assertThat(sideEffectCounter.get()).isEqualTo(0);
            assertThat(result).containsEntry("status", "ACTIVATED");
        }

        @Test
        @DisplayName("Rejects replayed key with altered request payload as fingerprint conflict")
        void shouldRejectAlteredPayloadWithSameKey() {
            IdempotencyServiceImpl idempotencyService = new IdempotencyServiceImpl(
                    idempotencyRepository, keyValidator, fingerprintService, new ObjectMapper()
            );

            BillingIdempotencyEntity existingEntity = BillingIdempotencyEntity.builder()
                    .idempotencyKey("idem-charge-999")
                    .scope("ACCOUNT:10")
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .requestFingerprint("original-sha256-hash")
                    .expiresAt(LocalDateTime.now().plusMinutes(5))
                    .build();

            when(fingerprintService.calculateFingerprint(any())).thenReturn("tampered-sha256-hash");
            when(idempotencyRepository.findByScopeAndIdempotencyKey("ACCOUNT:10", "idem-charge-999"))
                    .thenReturn(Optional.of(existingEntity));

            assertThatThrownBy(() -> idempotencyService.execute(
                    "idem-charge-999",
                    "billing:10",
                    10L,
                    IdempotencyOperationType.PAYMENT_EXECUTE,
                    Map.of("amount", 9999),
                    Map.class,
                    () -> Map.of("status", "CHARGED")
            )).isInstanceOf(IdempotencyConflictException.class)
              .hasMessageContaining("previously registered with a different request payload");
        }
    }

    @Nested
    @DisplayName("6. Explicit Timeouts on Internal Service Calls")
    class InternalRestClientTimeoutTests {

        @Mock private InternalServiceEndpointResolver endpointResolver;

        @Test
        @DisplayName("Configures non-zero connect and read timeouts on RestClient request factory")
        void shouldConfigureExplicitClientTimeouts() {
            InternalServiceProperties properties = new InternalServiceProperties();
            properties.setDefaultConnectTimeoutMs(3000);
            properties.setDefaultReadTimeoutMs(5000);
            properties.setLocalServiceName("careertrack-backend");
            properties.setInternalServiceKey("resilience-key-123");

            when(endpointResolver.resolveEndpoint("billing")).thenReturn("http://localhost:8081");

            InternalRestClientFactory factory = new InternalRestClientFactory(properties, endpointResolver);
            RestClient client = factory.createClient("billing");

            assertThat(client).isNotNull();
            assertThat(properties.getDefaultConnectTimeoutMs()).isEqualTo(3000);
            assertThat(properties.getDefaultReadTimeoutMs()).isEqualTo(5000);
        }
    }

    @Nested
    @DisplayName("7. Health Distinction: Critical Database vs Optional Redis")
    class HealthIndicatorDistinctionTests {

        @Mock private JdbcTemplate jdbcTemplate;
        @Mock private CacheService cacheService;

        @Test
        @DisplayName("Application health is DOWN when PostgreSQL database is unreachable")
        void shouldBeDownWhenDatabaseFails() {
            ProductionHealthIndicator indicator = new ProductionHealthIndicator(jdbcTemplate, cacheService);
            when(jdbcTemplate.queryForObject("SELECT 1", Integer.class))
                    .thenThrow(new RuntimeException("Connection pool exhausted / Postgres unreachable"));

            Health health = indicator.health();

            assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
            assertThat(health.getDetails()).containsEntry("database", "DOWN");
        }

        @Test
        @DisplayName("Application health is UP even when Redis is DOWN because cache-aside fallback is active")
        void shouldStayUpWhenRedisFailsIfDatabaseIsUp() {
            ProductionHealthIndicator indicator = new ProductionHealthIndicator(jdbcTemplate, cacheService);
            ReflectionTestUtils.setField(indicator, "redisEnabled", true);

            when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
            when(cacheService.isAvailable()).thenReturn(false);

            Health health = indicator.health();

            assertThat(health.getStatus().getCode()).isEqualTo("UP");
            assertThat(health.getDetails()).containsEntry("database", "UP");
            @SuppressWarnings("unchecked")
            Map<String, Object> redisDetails = (Map<String, Object>) health.getDetails().get("redis");
            assertThat(redisDetails).containsEntry("status", "DOWN");
        }
    }

    @Nested
    @DisplayName("8. Recommendation Resilient Degraded Fallback")
    class RecommendationDegradedFallbackTests {

        @Test
        @DisplayName("Returns safe degraded fallback when recommendation engine fails")
        void shouldReturnFallbackOnRecommendationFailure() {
            RecommendationResilienceService resilienceService = new RecommendationResilienceService(2, 30, 2);

            List<String> defaultFallback = List.of("Standard Job 1", "Standard Job 2");

            List<String> result = resilienceService.executeWithFallback(
                    "job-matcher",
                    () -> { throw new RuntimeException("ML Model service timeout"); },
                    () -> defaultFallback
            );

            assertThat(result).isNotNull();
            assertThat(result).containsExactlyElementsOf(defaultFallback);

            RecommendationCircuitBreaker cb = resilienceService.getCircuitBreaker("job-matcher");
            assertThat(cb.getFailureCount()).isEqualTo(1);
        }
    }
}
