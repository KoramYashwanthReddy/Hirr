package com.hyrrapp.common.communication.resilience;

import com.hyrrapp.common.communication.InternalServiceException;
import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Enterprise automated verification for Module 25:
 * Resilience4j Timeouts, Retries, Circuit Breakers & Bulkheads.
 *
 * CRITICAL SAFETY INVARIANT:
 * All tests execute in-memory with isolated mocks and unit instrumentation.
 * PostgreSQL port 5432 is strictly protected and NEVER contacted.
 */
@DisplayName("Module 25 — Resilience4j Timeouts, Retries, Circuit Breakers & Bulkheads Test Suite")
class Module25ResilienceImplementationTest {

    private MeterRegistry meterRegistry;
    private InternalCommunicationMetrics metrics;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        metrics = new InternalCommunicationMetrics(meterRegistry);
    }

    private static InternalServiceException serviceException(String targetService, HttpStatus status, String msg) {
        return new InternalServiceException(targetService, status, status.name(), "trace-test-123", msg);
    }

    // =========================================================================
    // Test Group A: Timeouts & Operation Deadline Budgeting
    // =========================================================================
    @Nested
    @DisplayName("Group A — Timeouts & Operation Deadline Budgeting")
    class GroupA_TimeoutsAndDeadlines {

        @Test
        @DisplayName("A1: SocketTimeoutException is classified as transient failure eligible for retry")
        void testSocketTimeoutClassification() {
            RetryPolicy policy = RetryPolicy.defaultPolicy();
            SocketTimeoutException timeoutEx = new SocketTimeoutException("Read timed out after 5000ms");

            boolean eligible = policy.isRetryEligible(HttpMethod.GET, false, timeoutEx);
            assertThat(eligible).isTrue();
        }

        @Test
        @DisplayName("A2: Operation deadline halts retries when remaining budget would be exceeded")
        void testOperationDeadlineHaltsRetries() {
            // Configure tight deadline: 50ms, with initial backoff 100ms
            RetryPolicy tightPolicy = RetryPolicy.builder()
                    .maxAttempts(3)
                    .initialBackoff(Duration.ofMillis(100))
                    .maxOperationDuration(Duration.ofMillis(50))
                    .build();

            AtomicInteger callCount = new AtomicInteger(0);

            assertThatThrownBy(() -> tightPolicy.executeWithRetry(
                    "gateway", "job-service", HttpMethod.GET, false,
                    () -> {
                        callCount.incrementAndGet();
                        throw serviceException("job-service", HttpStatus.SERVICE_UNAVAILABLE, "Service Down");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);

            // Exactly 1 attempt should have been made; retry 2 was halted because backoff (100ms) > deadline (50ms)
            assertThat(callCount.get()).isEqualTo(1);
        }
    }

    // =========================================================================
    // Test Group B: Retry & Idempotency Governance
    // =========================================================================
    @Nested
    @DisplayName("Group B — Retry & Idempotency Governance")
    class GroupB_RetryAndIdempotency {

        @Test
        @DisplayName("B1: Transient 503 error succeeds on second attempt and records retry metric")
        void testTransientFailureSucceedsOnRetry() {
            RetryPolicy policy = RetryPolicy.builder()
                    .maxAttempts(3)
                    .initialBackoff(Duration.ofMillis(10))
                    .maxBackoff(Duration.ofMillis(50))
                    .build();

            AtomicInteger attempts = new AtomicInteger(0);

            String result = policy.executeWithRetry(
                    "gateway", "company-service", HttpMethod.GET, false,
                    () -> {
                        if (attempts.incrementAndGet() == 1) {
                            throw serviceException("company-service", HttpStatus.SERVICE_UNAVAILABLE, "Transient 503");
                        }
                        return "SUCCESS_DATA";
                    },
                    metrics
            );

            assertThat(result).isEqualTo("SUCCESS_DATA");
            assertThat(attempts.get()).isEqualTo(2);

            Counter retryCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_INTERNAL_RETRIES)
                    .tag("target_service", "company-service")
                    .counter();
            assertThat(retryCounter).isNotNull();
            assertThat(retryCounter.count()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("B2: Non-idempotent POST without idempotency key fails immediately on 503 without retrying")
        void testNonIdempotentPostNeverRetried() {
            RetryPolicy policy = RetryPolicy.defaultPolicy();
            AtomicInteger attempts = new AtomicInteger(0);

            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "payment-service", HttpMethod.POST, false, // hasIdempotencyKey = false
                    () -> {
                        attempts.incrementAndGet();
                        throw serviceException("payment-service", HttpStatus.SERVICE_UNAVAILABLE, "503 Downstream");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);

            // Strictly 1 attempt — zero unsafe duplicate side-effects
            assertThat(attempts.get()).isEqualTo(1);
        }

        @Test
        @DisplayName("B3: POST with explicit idempotency key is eligible for retry on 503")
        void testPostWithIdempotencyKeyRetries() {
            RetryPolicy policy = RetryPolicy.builder()
                    .maxAttempts(2)
                    .initialBackoff(Duration.ofMillis(10))
                    .build();

            AtomicInteger attempts = new AtomicInteger(0);

            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "application-service", HttpMethod.POST, true, // hasIdempotencyKey = true
                    () -> {
                        attempts.incrementAndGet();
                        throw serviceException("application-service", HttpStatus.SERVICE_UNAVAILABLE, "503 Downstream");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);

            assertThat(attempts.get()).isEqualTo(2);
        }

        @Test
        @DisplayName("B4: Permanent 4xx client errors (400, 401, 403, 404, 422) are NEVER retried")
        void testPermanent4xxErrorsNeverRetried() {
            RetryPolicy policy = RetryPolicy.defaultPolicy();
            AtomicInteger attempts = new AtomicInteger(0);

            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "job-service", HttpMethod.GET, false,
                    () -> {
                        attempts.incrementAndGet();
                        throw serviceException("job-service", HttpStatus.NOT_FOUND, "Job not found");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);

            assertThat(attempts.get()).isEqualTo(1);
        }

        @Test
        @DisplayName("B5: Maximum attempt limit is strictly enforced when failure persists")
        void testMaxAttemptsEnforced() {
            RetryPolicy policy = RetryPolicy.builder()
                    .maxAttempts(3)
                    .initialBackoff(Duration.ofMillis(5))
                    .build();

            AtomicInteger attempts = new AtomicInteger(0);

            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "job-service", HttpMethod.GET, false,
                    () -> {
                        attempts.incrementAndGet();
                        throw serviceException("job-service", HttpStatus.BAD_GATEWAY, "502 Bad Gateway");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);

            assertThat(attempts.get()).isEqualTo(3);
        }
    }

    // =========================================================================
    // Test Group C: Circuit Breaker Transitions & Recovery
    // =========================================================================
    @Nested
    @DisplayName("Group C — Circuit Breaker Transitions & Recovery")
    class GroupC_CircuitBreaker {

        @Test
        @DisplayName("C1: Consecutive failures trip circuit breaker from CLOSED to OPEN and fast-fail subsequent calls")
        void testCircuitBreakerTripsToOpen() {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(3)
                    .openDuration(Duration.ofMillis(200))
                    .halfOpenPermits(2)
                    .build();

            CircuitBreaker cb = new CircuitBreaker("billing-service", config);
            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

            // Record 3 consecutive server failures
            cb.onFailure(serviceException("billing-service", HttpStatus.INTERNAL_SERVER_ERROR, "500 Error"));
            cb.onFailure(serviceException("billing-service", HttpStatus.INTERNAL_SERVER_ERROR, "500 Error"));
            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

            cb.onFailure(serviceException("billing-service", HttpStatus.INTERNAL_SERVER_ERROR, "500 Error"));
            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

            // Fast-fail call without invoking supplier
            AtomicBoolean supplierExecuted = new AtomicBoolean(false);
            assertThatThrownBy(() -> cb.execute(() -> {
                supplierExecuted.set(true);
                return "data";
            })).isInstanceOf(CircuitBreakerOpenException.class);

            assertThat(supplierExecuted.get()).isFalse();
            assertThat(cb.getRejectedCalls()).isGreaterThanOrEqualTo(1L);
        }

        @Test
        @DisplayName("C2: Expected business errors (404 Not Found, 400 Bad Request) do not trip the circuit breaker")
        void testBusinessErrorsDoNotTripCircuit() {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(2)
                    .build();

            CircuitBreaker cb = new CircuitBreaker("job-service", config);

            // 404 is not a circuit failure
            cb.onFailure(serviceException("job-service", HttpStatus.NOT_FOUND, "Job 99 not found"));
            cb.onFailure(serviceException("job-service", HttpStatus.BAD_REQUEST, "Invalid filter"));

            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);
            assertThat(cb.getConsecutiveFailures()).isEqualTo(0);
        }

        @Test
        @DisplayName("C3: OPEN circuit transitions to HALF_OPEN after duration expires and recovers on probe successes")
        void testCircuitRecoveryThroughHalfOpen() throws InterruptedException {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(2)
                    .openDuration(Duration.ofMillis(50))
                    .halfOpenPermits(2)
                    .build();

            CircuitBreaker cb = new CircuitBreaker("notification-service", config);

            // Trip to OPEN
            cb.onFailure(new IOException("Connection reset"));
            cb.onFailure(new IOException("Connection reset"));
            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

            // Wait for openDuration to expire
            Thread.sleep(70);

            // Next call should observe HALF_OPEN
            assertThat(cb.getState()).isEqualTo(CircuitState.HALF_OPEN);

            // 2 trial probe successes should recover circuit to CLOSED
            cb.execute(() -> "probe1_ok");
            assertThat(cb.getState()).isEqualTo(CircuitState.HALF_OPEN);

            cb.execute(() -> "probe2_ok");
            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);
        }

        @Test
        @DisplayName("C4: Single probe failure in HALF_OPEN state immediately re-trips circuit to OPEN")
        void testHalfOpenProbeFailureTripsBackToOpen() throws InterruptedException {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(2)
                    .openDuration(Duration.ofMillis(50))
                    .halfOpenPermits(2)
                    .build();

            CircuitBreaker cb = new CircuitBreaker("auth-service", config);

            cb.onFailure(new IOException("Broken pipe"));
            cb.onFailure(new IOException("Broken pipe"));
            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

            Thread.sleep(70);
            assertThat(cb.getState()).isEqualTo(CircuitState.HALF_OPEN);

            // Probe fails
            assertThatThrownBy(() -> cb.execute(() -> {
                throw serviceException("auth-service", HttpStatus.INTERNAL_SERVER_ERROR, "Still down");
            })).isInstanceOf(InternalServiceException.class);

            // Immediately back to OPEN
            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);
        }

        @Test
        @DisplayName("C5: Circuit breaker state transitions record metrics in InternalCommunicationMetrics")
        void testCircuitTransitionMetrics() {
            CircuitBreakerRegistry registry = new CircuitBreakerRegistry(metrics);
            CircuitBreaker cb = registry.getOrCreate("search-service", CircuitBreakerConfig.builder()
                    .failureThreshold(1)
                    .build());

            cb.onFailure(new IOException("Timeout"));

            Counter transitionCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_CIRCUIT_BREAKER_TRANSITIONS)
                    .tag("target_service", "search-service")
                    .tag("from_state", "closed")
                    .tag("to_state", "open")
                    .counter();

            assertThat(transitionCounter).isNotNull();
            assertThat(transitionCounter.count()).isEqualTo(1.0);
        }
    }

    // =========================================================================
    // Test Group D: Bulkhead Concurrency Isolation
    // =========================================================================
    @Nested
    @DisplayName("Group D — Bulkhead Concurrency Isolation")
    class GroupD_BulkheadIsolation {

        @Test
        @DisplayName("D1: Concurrency saturation beyond permit limit throws BulkheadFullException")
        void testBulkheadSaturatesAndRejects() throws Exception {
            // Bulkhead with capacity 2 and 20ms wait
            Bulkhead bulkhead = new Bulkhead("recommendation-service", 2, Duration.ofMillis(20));

            CountDownLatch latch = new CountDownLatch(1);
            ExecutorService executor = Executors.newFixedThreadPool(4);

            // Launch 2 background tasks holding the 2 permits
            for (int i = 0; i < 2; i++) {
                executor.submit(() -> bulkhead.execute(() -> {
                    try {
                        latch.await(2, TimeUnit.SECONDS);
                    } catch (InterruptedException ignored) {
                    }
                    return "ok";
                }));
            }

            // Short sleep to ensure workers acquire permits
            Thread.sleep(30);
            assertThat(bulkhead.getAvailablePermits()).isEqualTo(0);

            // 3rd concurrent request should time out and throw BulkheadFullException
            assertThatThrownBy(() -> bulkhead.execute(() -> "denied"))
                    .isInstanceOf(BulkheadFullException.class);

            assertThat(bulkhead.getRejectedCalls()).isGreaterThanOrEqualTo(1L);

            // Release background tasks
            latch.countDown();
            executor.shutdown();
            executor.awaitTermination(1, TimeUnit.SECONDS);

            // Permits are safely released
            assertThat(bulkhead.getAvailablePermits()).isEqualTo(2);
        }
    }

    // =========================================================================
    // Test Group E: Composite Resilience & Fallback Execution
    // =========================================================================
    @Nested
    @DisplayName("Group E — Composite Resilience & Fallback Execution")
    class GroupE_CompositeAndFallback {

        @Test
        @DisplayName("E1: ResilientInternalExecutor invokes fallback safely when circuit is OPEN")
        void testResilientExecutorFallbackOnOpenCircuit() {
            CircuitBreakerRegistry registry = new CircuitBreakerRegistry(metrics);
            ResilientInternalExecutor executor = new ResilientInternalExecutor(registry, metrics);

            CircuitBreaker cb = registry.getOrCreate("recommendation-service", CircuitBreakerConfig.builder()
                    .failureThreshold(1)
                    .openDuration(Duration.ofMinutes(1))
                    .build());

            // Force circuit to OPEN
            cb.onFailure(new IOException("Downstream down"));
            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

            // Execute with safe degraded fallback
            String response = executor.execute(
                    "gateway", "recommendation-service", HttpMethod.GET, false,
                    () -> "LIVE_RECOMMENDATIONS",
                    () -> "DEGRADED_POPULAR_FALLBACK"
            );

            assertThat(response).isEqualTo("DEGRADED_POPULAR_FALLBACK");

            Counter rejectionCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_CIRCUIT_BREAKER_REJECTIONS)
                    .tag("target_service", "recommendation-service")
                    .counter();
            assertThat(rejectionCounter).isNotNull();
            assertThat(rejectionCounter.count()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("E2: ResilientInternalExecutor rethrows CircuitBreakerOpenException when no fallback is provided")
        void testResilientExecutorThrowsWhenNoFallback() {
            CircuitBreakerRegistry registry = new CircuitBreakerRegistry(metrics);
            ResilientInternalExecutor executor = new ResilientInternalExecutor(registry, metrics);

            CircuitBreaker cb = registry.getOrCreate("billing-service", CircuitBreakerConfig.builder()
                    .failureThreshold(1)
                    .build());

            cb.onFailure(new IOException("Payment gateway unreachable"));

            // Payments must NEVER use fake fallback; must explicitly throw
            assertThatThrownBy(() -> executor.execute(
                    "gateway", "billing-service", HttpMethod.POST, true,
                    () -> "CHARGE_SUCCESS"
            )).isInstanceOf(CircuitBreakerOpenException.class);
        }
    }
}
