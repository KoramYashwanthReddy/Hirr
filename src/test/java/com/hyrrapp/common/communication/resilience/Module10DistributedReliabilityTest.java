package com.hyrrapp.common.communication.resilience;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalServiceException;
import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.billing.idempotency.BillingIdempotencyEntity;
import com.hyrrapp.modules.billing.idempotency.BillingIdempotencyRepository;
import com.hyrrapp.modules.billing.idempotency.IdempotencyConflictException;
import com.hyrrapp.modules.billing.idempotency.IdempotencyFingerprintService;
import com.hyrrapp.modules.billing.idempotency.IdempotencyInProgressException;
import com.hyrrapp.modules.billing.idempotency.IdempotencyKeyValidator;
import com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType;
import com.hyrrapp.modules.billing.idempotency.IdempotencyRecordStatus;
import com.hyrrapp.modules.billing.idempotency.IdempotencyServiceImpl;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * MODULE 10 SPECIFICATION TEST SUITE:
 * Distributed Reliability Foundation — Timeouts, Retries, Circuit Breakers, Bulkheads,
 * Idempotency & Correlation-ID Lifecycle.
 */
@DisplayName("Module 10: Distributed Reliability Foundation Tests")
public class Module10DistributedReliabilityTest {

    private SimpleMeterRegistry meterRegistry;
    private InternalCommunicationMetrics metrics;
    private InternalServiceProperties properties;
    private CircuitBreakerRegistry circuitBreakerRegistry;
    private ResilientInternalExecutor executor;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        metrics = new InternalCommunicationMetrics(meterRegistry);
        properties = new InternalServiceProperties();
        properties.setInternalServiceKey("module10-internal-hmac-fixture-key");
        circuitBreakerRegistry = new CircuitBreakerRegistry();
        executor = new ResilientInternalExecutor(circuitBreakerRegistry, metrics);

        CorrelationContext.clear();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        MDC.clear();
    }

    private static InternalServiceException serviceException(String targetService, HttpStatus status, String msg) {
        return new InternalServiceException(targetService, status, status.name(), "c-trace-m10", msg);
    }

    // =========================================================================
    // 1. TIMEOUTS & OPERATION DEADLINE MANAGEMENT
    // =========================================================================
    @Nested
    @DisplayName("1. Timeouts & Deadline Management")
    class TimeoutAndDeadlineTests {

        @Test
        @DisplayName("Configured timeouts are bounded and validated on startup")
        void testConfiguredTimeoutsValidated() {
            properties.setDefaultConnectTimeoutMs(2500);
            properties.setDefaultReadTimeoutMs(4500);
            properties.validateConfiguration();

            assertThat(properties.getDefaultConnectTimeoutMs()).isEqualTo(2500);
            assertThat(properties.getDefaultReadTimeoutMs()).isEqualTo(4500);

            // Negative connect timeout fails closed
            properties.setDefaultConnectTimeoutMs(-1);
            assertThatThrownBy(() -> properties.validateConfiguration())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("defaultConnectTimeoutMs must be positive");
        }

        @Test
        @DisplayName("SocketTimeoutException is recognized as a transient retry-eligible failure")
        void testSocketTimeoutRetryEligibility() {
            RetryPolicy policy = RetryPolicy.defaultPolicy();
            SocketTimeoutException socketTimeout = new SocketTimeoutException("Read timed out after 5000ms");

            assertThat(policy.isRetryEligible(HttpMethod.GET, false, socketTimeout)).isTrue();
            assertThat(policy.isRetryEligible(HttpMethod.HEAD, false, socketTimeout)).isTrue();
            assertThat(policy.isRetryEligible(HttpMethod.PUT, true, socketTimeout)).isTrue();

            // Non-idempotent POST without idempotency key must NEVER be retried on timeout
            assertThat(policy.isRetryEligible(HttpMethod.POST, false, socketTimeout)).isFalse();
        }

        @Test
        @DisplayName("Operation deadline bounds retry loop so remaining budget cannot be exceeded")
        void testOperationDeadlineBudgeting() {
            RetryPolicy budgetPolicy = RetryPolicy.builder()
                    .maxAttempts(4)
                    .initialBackoff(Duration.ofMillis(80))
                    .maxOperationDuration(Duration.ofMillis(50)) // Tight budget
                    .build();

            AtomicInteger calls = new AtomicInteger(0);

            assertThatThrownBy(() -> budgetPolicy.executeWithRetry(
                    "gateway", "billing-service", HttpMethod.GET, false,
                    () -> {
                        calls.incrementAndGet();
                        throw serviceException("billing-service", HttpStatus.SERVICE_UNAVAILABLE, "Unavailable");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);

            // Only 1 attempt permitted because backoff (80ms) exceeds deadline budget (50ms)
            assertThat(calls.get()).isEqualTo(1);
        }
    }

    // =========================================================================
    // 2. RETRY SAFETY & CLIENT ERROR PREVENTION
    // =========================================================================
    @Nested
    @DisplayName("2. Retry Safety & Client Error Prevention")
    class RetrySafetyTests {

        @Test
        @DisplayName("Transient 503 Service Unavailable is retried with backoff up to limit")
        void testTransient503RetriedUpToLimit() {
            RetryPolicy policy = RetryPolicy.builder()
                    .maxAttempts(3)
                    .initialBackoff(Duration.ofMillis(5))
                    .maxBackoff(Duration.ofMillis(10))
                    .build();

            AtomicInteger calls = new AtomicInteger(0);

            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "job-service", HttpMethod.GET, false,
                    () -> {
                        calls.incrementAndGet();
                        throw serviceException("job-service", HttpStatus.SERVICE_UNAVAILABLE, "Warmup");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);

            assertThat(calls.get()).isEqualTo(3);
        }

        @Test
        @DisplayName("Client errors (4xx) are NEVER retried under any circumstances")
        void testClientErrorsNeverRetried() {
            RetryPolicy policy = RetryPolicy.builder().maxAttempts(5).build();

            // 400 Bad Request
            AtomicInteger calls400 = new AtomicInteger(0);
            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "auth-service", HttpMethod.GET, false,
                    () -> {
                        calls400.incrementAndGet();
                        throw serviceException("auth-service", HttpStatus.BAD_REQUEST, "Bad Input");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);
            assertThat(calls400.get()).isEqualTo(1);

            // 401 Unauthorized
            AtomicInteger calls401 = new AtomicInteger(0);
            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "auth-service", HttpMethod.GET, false,
                    () -> {
                        calls401.incrementAndGet();
                        throw serviceException("auth-service", HttpStatus.UNAUTHORIZED, "Invalid Token");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);
            assertThat(calls401.get()).isEqualTo(1);

            // 404 Not Found
            AtomicInteger calls404 = new AtomicInteger(0);
            assertThatThrownBy(() -> policy.executeWithRetry(
                    "gateway", "job-service", HttpMethod.GET, false,
                    () -> {
                        calls404.incrementAndGet();
                        throw serviceException("job-service", HttpStatus.NOT_FOUND, "Job Missing");
                    },
                    metrics
            )).isInstanceOf(InternalServiceException.class);
            assertThat(calls404.get()).isEqualTo(1);
        }
    }

    // =========================================================================
    // 3. CIRCUIT BREAKERS & SAFE FALLBACKS
    // =========================================================================
    @Nested
    @DisplayName("3. Circuit Breakers & Safe Fallbacks")
    class CircuitBreakerTests {

        @Test
        @DisplayName("Circuit breaker trips to OPEN after threshold failures and fast-fails requests")
        void testCircuitBreakerTripsAndFastFails() {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(3)
                    .openDuration(Duration.ofMillis(200))
                    .build();

            CircuitBreaker cb = new CircuitBreaker("billing-service", config);
            assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

            cb.onFailure(serviceException("billing-service", HttpStatus.INTERNAL_SERVER_ERROR, "DB Down"));
            cb.onFailure(serviceException("billing-service", HttpStatus.INTERNAL_SERVER_ERROR, "DB Down"));
            cb.onFailure(serviceException("billing-service", HttpStatus.INTERNAL_SERVER_ERROR, "DB Down"));

            assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);
            assertThatThrownBy(cb::acquirePermission)
                    .isInstanceOf(CircuitBreakerOpenException.class)
                    .hasMessageContaining("billing-service");
        }

        @Test
        @DisplayName("Executor triggers safe fallback when Circuit Breaker is OPEN")
        void testExecutorFallbackOnOpenCircuit() {
            CircuitBreaker cb = circuitBreakerRegistry.getOrCreate("recommendation-service",
                    CircuitBreakerConfig.builder().failureThreshold(1).openDuration(Duration.ofSeconds(10)).build());

            cb.onFailure(serviceException("recommendation-service", HttpStatus.SERVICE_UNAVAILABLE, "OOM"));

            String fallbackResult = executor.execute(
                    "gateway", "recommendation-service", HttpMethod.GET, false,
                    () -> "live-recommendations",
                    () -> "cached-popular-recommendations" // Safe degraded fallback
            );

            assertThat(fallbackResult).isEqualTo("cached-popular-recommendations");
        }
    }

    // =========================================================================
    // 4. BULKHEAD RESOURCE PROTECTION
    // =========================================================================
    @Nested
    @DisplayName("4. Bulkhead Resource Protection")
    class BulkheadTests {

        @Test
        @DisplayName("Bulkhead enforces concurrency limits and rejects excessive in-flight calls")
        void testBulkheadConcurrencyLimitEnforced() {
            Bulkhead bulkhead = new Bulkhead("jobs-service", 2, Duration.ofMillis(20));

            // Acquire 2 permits
            bulkhead.acquirePermission();
            bulkhead.acquirePermission();
            assertThat(bulkhead.getMaxConcurrentCalls() - bulkhead.getAvailablePermits()).isEqualTo(2);

            // 3rd permit attempt must time out and throw BulkheadFullException
            assertThatThrownBy(bulkhead::acquirePermission)
                    .isInstanceOf(BulkheadFullException.class)
                    .hasMessageContaining("jobs-service");

            // Release 1 permit
            bulkhead.releasePermission();
            assertThat(bulkhead.getMaxConcurrentCalls() - bulkhead.getAvailablePermits()).isEqualTo(1);

            // Now permit can be acquired again
            bulkhead.acquirePermission();
            assertThat(bulkhead.getMaxConcurrentCalls() - bulkhead.getAvailablePermits()).isEqualTo(2);
        }
    }

    // =========================================================================
    // 5. DISTRIBUTED IDEMPOTENCY & FINGERPRINT VERIFICATION
    // =========================================================================
    @Nested
    @DisplayName("5. Distributed Idempotency & Fingerprint Verification")
    class IdempotencyTests {

        @Test
        @DisplayName("First request claims idempotency key; subsequent identical request replays cached response")
        void testIdempotencyHitReplaysCachedResponse() {
            BillingIdempotencyRepository repository = mock(BillingIdempotencyRepository.class);
            IdempotencyKeyValidator validator = new IdempotencyKeyValidator();
            IdempotencyFingerprintService fingerprintService = new IdempotencyFingerprintService(new ObjectMapper());
            IdempotencyServiceImpl idempotencyService = new IdempotencyServiceImpl(
                    repository, validator, fingerprintService, new ObjectMapper()
            );

            String key = "checkout_key_101";
            String scope = "ACCOUNT:42";
            Map<String, Object> payload = Map.of("planId", "pro_tier", "amount", 199.00);

            // Simulate completed record in DB
            BillingIdempotencyEntity completed = BillingIdempotencyEntity.builder()
                    .id(1L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .billingAccountId(42L)
                    .operationType(IdempotencyOperationType.CHECKOUT_CREATE)
                    .requestFingerprint(fingerprintService.calculateFingerprint(payload))
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .responsePayload("{\"status\":\"ACTIVE\",\"subscriptionId\":\"sub_999\"}")
                    .createdAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(24))
                    .build();

            when(repository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(completed));

            AtomicInteger executionCount = new AtomicInteger(0);
            Map<?, ?> result = idempotencyService.execute(
                    key, scope, 42L, IdempotencyOperationType.CHECKOUT_CREATE, payload, Map.class,
                    () -> {
                        executionCount.incrementAndGet();
                        return Map.of("status", "ACTIVE", "subscriptionId", "sub_999");
                    }
            );

            // Operation closure was never called (no side-effects duplicated)
            assertThat(executionCount.get()).isEqualTo(0);
            assertThat(result.get("subscriptionId")).isEqualTo("sub_999");
        }

        @Test
        @DisplayName("Reusing idempotency key with conflicting payload throws IdempotencyConflictException")
        void testPayloadConflictRejection() {
            BillingIdempotencyRepository repository = mock(BillingIdempotencyRepository.class);
            IdempotencyKeyValidator validator = new IdempotencyKeyValidator();
            IdempotencyFingerprintService fingerprintService = new IdempotencyFingerprintService(new ObjectMapper());
            IdempotencyServiceImpl idempotencyService = new IdempotencyServiceImpl(
                    repository, validator, fingerprintService, new ObjectMapper()
            );

            String key = "checkout_key_102";
            String scope = "ACCOUNT:42";
            Map<String, Object> originalPayload = Map.of("planId", "pro_tier", "amount", 199.00);
            Map<String, Object> conflictingPayload = Map.of("planId", "enterprise_tier", "amount", 999.00);

            BillingIdempotencyEntity existing = BillingIdempotencyEntity.builder()
                    .id(2L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .billingAccountId(42L)
                    .operationType(IdempotencyOperationType.CHECKOUT_CREATE)
                    .requestFingerprint(fingerprintService.calculateFingerprint(originalPayload))
                    .status(IdempotencyRecordStatus.SUCCEEDED)
                    .responsePayload("{\"status\":\"ACTIVE\"}")
                    .build();

            when(repository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(existing));

            assertThatThrownBy(() -> idempotencyService.execute(
                    key, scope, 42L, IdempotencyOperationType.CHECKOUT_CREATE, conflictingPayload, Map.class,
                    () -> Map.of("status", "NEW")
            )).isInstanceOf(IdempotencyConflictException.class);
        }

        @Test
        @DisplayName("Concurrent request on in-progress operation throws IdempotencyInProgressException")
        void testConcurrentInProgressRejection() {
            BillingIdempotencyRepository repository = mock(BillingIdempotencyRepository.class);
            IdempotencyKeyValidator validator = new IdempotencyKeyValidator();
            IdempotencyFingerprintService fingerprintService = new IdempotencyFingerprintService(new ObjectMapper());
            IdempotencyServiceImpl idempotencyService = new IdempotencyServiceImpl(
                    repository, validator, fingerprintService, new ObjectMapper()
            );

            String key = "checkout_key_103";
            String scope = "ACCOUNT:42";
            Map<String, Object> payload = Map.of("planId", "pro_tier");

            BillingIdempotencyEntity inProgress = BillingIdempotencyEntity.builder()
                    .id(3L)
                    .idempotencyKey(key)
                    .scope(scope)
                    .billingAccountId(42L)
                    .operationType(IdempotencyOperationType.CHECKOUT_CREATE)
                    .requestFingerprint(fingerprintService.calculateFingerprint(payload))
                    .status(IdempotencyRecordStatus.IN_PROGRESS)
                    .ownerWorkerId("worker-alpha")
                    .expiresAt(LocalDateTime.now().plusMinutes(5)) // Active lease
                    .build();

            when(repository.findByScopeAndIdempotencyKey(scope, key)).thenReturn(Optional.of(inProgress));

            assertThatThrownBy(() -> idempotencyService.execute(
                    key, scope, 42L, IdempotencyOperationType.CHECKOUT_CREATE, payload, Map.class,
                    () -> Map.of("status", "NEW")
            )).isInstanceOf(IdempotencyInProgressException.class);
        }
    }

    // =========================================================================
    // 6. CORRELATION ID LIFECYCLE & INJECTION PREVENTION
    // =========================================================================
    @Nested
    @DisplayName("6. Correlation-ID Lifecycle & Injection Prevention")
    class CorrelationLifecycleTests {

        @Test
        @DisplayName("Valid correlation ID is accepted and preserved")
        void testValidCorrelationIdPreserved() {
            String validId = "c-client-req-847291a";
            String sanitized = CorrelationContext.sanitizeOrGenerate(validId);
            assertThat(sanitized).isEqualTo(validId);
        }

        @Test
        @DisplayName("Malformed, oversized, or log-injection correlation IDs are safely replaced with UUIDv4")
        void testDangerousCorrelationIdSanitized() {
            // Malformed with control characters / log injection
            String injectionId = "c-valid\r\nINJECTED_HEADER: evil";
            String sanitized1 = CorrelationContext.sanitizeOrGenerate(injectionId);
            assertThat(sanitized1).isNotEqualTo(injectionId);
            assertThat(UUID.fromString(sanitized1)).isNotNull();

            // Oversized (> 64 chars)
            String oversizedId = "a".repeat(100);
            String sanitized2 = CorrelationContext.sanitizeOrGenerate(oversizedId);
            assertThat(sanitized2).isNotEqualTo(oversizedId);
            assertThat(UUID.fromString(sanitized2)).isNotNull();

            // Null or blank
            String sanitized3 = CorrelationContext.sanitizeOrGenerate("");
            assertThat(UUID.fromString(sanitized3)).isNotNull();
        }

        @Test
        @DisplayName("CorrelationContext binds and unbinds cleanly from MDC")
        void testMdcBindingAndCleanup() {
            String cid = "c-test-trace-1234";
            CorrelationContext.setCorrelationId(cid);

            assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isEqualTo(cid);
            assertThat(CorrelationContext.getCorrelationId()).isEqualTo(cid);

            CorrelationContext.clear();
            assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isNull();
            assertThat(CorrelationContext.getCorrelationId()).isEmpty();
        }
    }
}
