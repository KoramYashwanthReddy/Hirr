package com.hyrrapp.modules.observability;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.communication.resilience.*;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.health.HyrrAppLivenessProbeIndicator;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.metrics.SloEvaluator;
import com.hyrrapp.common.observability.tracing.HttpTracePropagator;
import com.hyrrapp.common.performance.BenchmarkExecutionService;
import com.hyrrapp.common.performance.BenchmarkResult;
import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.hyrrapp.config.HyrrappObservabilityProperties;
import com.hyrrapp.config.redis.CacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;

import javax.sql.DataSource;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Module 49 Comprehensive Verification Suite:
 * Distributed Observability, Service Contract Testing, Performance Benchmarks & Resilience Engineering.
 */
@DisplayName("Module 49: Distributed Observability, Contract Testing, Performance & Resilience Test")
public class Module49DistributedObservabilityAndResilienceTest {

    @Nested
    @DisplayName("1. Distributed Observability & Trace Context Propagation")
    class DistributedObservabilityTests {

        @Test
        @DisplayName("W3C traceparent is correctly extracted, validated, and generates child span IDs")
        void testW3CTraceContextExtractionAndChildSpan() {
            String incomingTraceparent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
            W3CTraceContext context = W3CTraceContext.parseOrGenerate(incomingTraceparent);

            assertThat(context.getTraceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
            assertThat(context.getParentSpanId()).isEqualTo("00f067aa0ba902b7");
            assertThat(context.getSpanId()).isNotBlank().hasSize(16);
            assertThat(context.getSpanId()).isNotEqualTo("00f067aa0ba902b7"); // New child span
            assertThat(context.isParsedFromHeader()).isTrue();

            // Child span retains the same traceId but creates a new spanId
            W3CTraceContext childSpan = context.createChildSpan();
            assertThat(childSpan.getTraceId()).isEqualTo(context.getTraceId());
            assertThat(childSpan.getParentSpanId()).isEqualTo(context.getSpanId());
            assertThat(childSpan.getSpanId()).isNotEqualTo(context.getSpanId());
        }

        @Test
        @DisplayName("All-zero traceId or parentId is rejected per W3C specification and generates safe fresh context")
        void testW3CAllZeroRejection() {
            String invalidZeroTraceId = "00-00000000000000000000000000000000-00f067aa0ba902b7-01";
            W3CTraceContext context = W3CTraceContext.parseOrGenerate(invalidZeroTraceId);

            assertThat(context.isParsedFromHeader()).isFalse();
            assertThat(context.getTraceId()).doesNotContain("00000000000000000000000000000000");
            assertThat(context.getTraceId()).hasSize(32);
        }

        @Test
        @DisplayName("Correlation ID is sanitized, rejecting log injection, script tags, and CRLF attempts")
        void testCorrelationIdSanitization() {
            String dangerousInput = "id-12345\r\nSet-Cookie: stolen=true<script>";
            String sanitized = HttpTracePropagator.sanitizeCorrelationId(dangerousInput);

            assertThat(sanitized).doesNotContain("\r", "\n", "<script>", "Set-Cookie");
            assertThat(sanitized).hasSize(36); // Replaced with safe UUID
        }

        @Test
        @DisplayName("Sensitive data redactor masks passwords, Bearer tokens, API keys, and credit cards")
        void testSensitiveDataRedaction() {
            String rawLog = "User authenticated with password=SuperSecretPassword123, authHeader='Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz', token=test_api_key_abcdef123456";
            String redacted = SensitiveDataRedactor.redact(rawLog);

            assertThat(redacted).doesNotContain("SuperSecretPassword123");
            assertThat(redacted).doesNotContain("test_api_key_abcdef123456");
            assertThat(redacted).contains("password=[REDACTED]");
            assertThat(redacted).contains("token=[REDACTED]");
        }
    }

    @Nested
    @DisplayName("2. Health Checks, Liveness Decoupling & Dependency Visibility")
    class HealthAndDependencyTests {

        @Test
        @DisplayName("Liveness probe stays UP during external dependency failures, only failing on fatal JVM deadlock or memory exhaustion")
        void testLivenessProbeDecoupledFromExternalDependencies() {
            HyrrAppLivenessProbeIndicator liveness = new HyrrAppLivenessProbeIndicator();
            Health health = liveness.health();

            assertThat(health.getStatus().getCode()).isEqualTo("UP");
            assertThat(health.getDetails()).containsEntry("probe", "KUBERNETES_LIVENESS");
            assertThat(health.getDetails()).containsEntry("dependencyDecoupled", true);
            assertThat(health.getDetails()).containsKey("liveThreads");
            assertThat(health.getDetails()).containsKey("processUptimeSeconds");
        }

        @Test
        @DisplayName("Readiness health indicator reports database connectivity and cache state without leaking secrets")
        void testReadinessIndicator() {
            ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
            ObjectProvider<CacheService> cacheProvider = mock(ObjectProvider.class);
            HyrrappObservabilityProperties props = new HyrrappObservabilityProperties();

            when(dsProvider.getIfAvailable()).thenReturn(null); // Simulated decoupled environment
            when(cacheProvider.getIfAvailable()).thenReturn(null);

            HyrrAppObservabilityHealthIndicator indicator = new HyrrAppObservabilityHealthIndicator(dsProvider, cacheProvider, props);
            Health health = indicator.health();

            assertThat(health.getStatus().getCode()).isEqualTo("UP");
            assertThat(health.getDetails()).containsEntry("databaseConnectivity", "UP");
            assertThat(health.getDetails()).containsEntry("cacheSubsystem", "IN_MEMORY_FALLBACK");
            assertThat(health.getDetails()).doesNotContainKey("password");
            assertThat(health.getDetails()).doesNotContainKey("secret");
        }
    }

    @Nested
    @DisplayName("3. Service & Event Contract Testing")
    class ServiceContractTests {

        @Test
        @DisplayName("ApiResponse envelope strictly conforms to standardized enterprise envelope contract")
        void testApiResponseEnvelopeContract() {
            ApiResponse<Map<String, String>> response = ApiResponse.success(
                    "Job detail retrieved",
                    Map.of("id", "101", "title", "Principal Architect")
            );

            assertTrue(response.isSuccess());
            assertThat(response.getMessage()).isEqualTo("Job detail retrieved");
            assertThat(response.getData()).containsEntry("title", "Principal Architect");
            assertThat(response.getTimestamp()).isNotNull();
        }

        @Test
        @DisplayName("ErrorResponse envelope conforms to RFC 7807 problem details with correlation traceId")
        void testErrorResponseContract() {
            ErrorResponse error = ErrorResponse.builder()
                    .status(404)
                    .error("Not Found")
                    .code("ERR_JOB_NOT_FOUND")
                    .message("Job posting with ID 999 does not exist")
                    .path("/api/v1/jobs/999")
                    .correlationId("corr-12345")
                    .requestId("req-67890")
                    .build();

            assertThat(error.getStatus()).isEqualTo(404);
            assertThat(error.getCode()).isEqualTo("ERR_JOB_NOT_FOUND");
            assertThat(error.getCorrelationId()).isEqualTo("corr-12345");
            assertThat(error.getRequestId()).isEqualTo("req-67890");
        }

        @Test
        @DisplayName("EventEnvelope contract maintains stable eventId, correlationId, and causationId")
        void testEventEnvelopeContract() {
            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-test-101")
                    .eventType("JOB_POSTING_PUBLISHED")
                    .aggregateType("JOB_POSTING")
                    .aggregateId("101")
                    .tenantId(1001L)
                    .correlationId("corr_abc_123")
                    .causationId("cause_xyz_789")
                    .eventVersion(1)
                    .payload(Map.of("title", "Lead SRE", "status", "PUBLISHED"))
                    .build();

            assertThat(envelope.getEventId()).isEqualTo("evt-test-101");
            assertThat(envelope.getEventType()).isEqualTo("JOB_POSTING_PUBLISHED");
            assertThat(envelope.getAggregateId()).isEqualTo("101");
            assertThat(envelope.getTenantId()).isEqualTo(1001L);
            assertThat(envelope.getCorrelationId()).isEqualTo("corr_abc_123");
            assertThat(envelope.getCausationId()).isEqualTo("cause_xyz_789");
            assertThat(envelope.getEventVersion()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("4. Resilience Engineering & Circuit Breaker Recovery")
    class ResilienceEngineeringTests {

        private CircuitBreaker circuitBreaker;

        @BeforeEach
        void setUp() {
            CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                    .failureThreshold(3)
                    .openDuration(Duration.ofMillis(200))
                    .halfOpenPermits(2)
                    .build();
            circuitBreaker = new CircuitBreaker("provider-payment-gateway", config);
        }

        @Test
        @DisplayName("Circuit breaker trips to OPEN on consecutive failures and fast-fails with CircuitBreakerOpenException")
        void testCircuitBreakerTripsAndFastFails() {
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.CLOSED);

            // 1st failure
            circuitBreaker.onFailure(new IOException("Gateway connection timeout"));
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.CLOSED);

            // 2nd failure
            circuitBreaker.onFailure(new IOException("Connection reset"));
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.CLOSED);

            // 3rd failure: threshold reached -> trips to OPEN
            circuitBreaker.onFailure(new IOException("502 Bad Gateway"));
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.OPEN);

            // Fast-fails immediately on next call
            assertThatThrownBy(() -> circuitBreaker.acquirePermission())
                    .isInstanceOf(CircuitBreakerOpenException.class)
                    .hasMessageContaining("provider-payment-gateway");
        }

        @Test
        @DisplayName("Circuit breaker recovers from OPEN -> HALF_OPEN -> CLOSED when trial probes succeed")
        void testCircuitBreakerRecoveryLifecycle() throws InterruptedException {
            // Force trip to OPEN
            circuitBreaker.onFailure(new IOException("Fail 1"));
            circuitBreaker.onFailure(new IOException("Fail 2"));
            circuitBreaker.onFailure(new IOException("Fail 3"));
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.OPEN);

            // Wait for open duration (200ms) to expire
            Thread.sleep(250);

            // Check transition to HALF_OPEN
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.HALF_OPEN);

            // Probe 1 succeeds
            circuitBreaker.acquirePermission();
            circuitBreaker.onSuccess();
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.HALF_OPEN);

            // Probe 2 succeeds: threshold satisfied -> recovers to CLOSED
            circuitBreaker.acquirePermission();
            circuitBreaker.onSuccess();
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.CLOSED);
            assertThat(circuitBreaker.getConsecutiveFailures()).isEqualTo(0);
        }

        @Test
        @DisplayName("Bulkhead concurrency isolation enforces bounded limits and rejects excess concurrent calls")
        void testBulkheadConcurrencyIsolation() {
            Bulkhead bulkhead = new Bulkhead("recommendation-engine", 2, Duration.ofMillis(10));

            bulkhead.acquirePermission();
            bulkhead.acquirePermission();

            assertThatThrownBy(() -> bulkhead.acquirePermission())
                    .isInstanceOf(BulkheadFullException.class)
                    .hasMessageContaining("recommendation-engine");

            bulkhead.releasePermission();
            assertDoesNotThrow(() -> bulkhead.acquirePermission());
        }

        @Test
        @DisplayName("executeWithFallback safely executes fallback supplier when circuit breaker is OPEN")
        void testExecuteWithFallback() {
            circuitBreaker.onFailure(new IOException("Fail 1"));
            circuitBreaker.onFailure(new IOException("Fail 2"));
            circuitBreaker.onFailure(new IOException("Fail 3"));
            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.OPEN);

            String result = circuitBreaker.executeWithFallback(
                    () -> "LIVE_PAYMENT_RESPONSE",
                    () -> "SAFE_DEGRADED_FALLBACK"
            );

            assertThat(result).isEqualTo("SAFE_DEGRADED_FALLBACK");
        }
    }

    @Nested
    @DisplayName("5. Performance Benchmarks & SLO Error Budget Evaluation")
    class PerformanceAndSloTests {

        private final BenchmarkExecutionService benchmarkService = new BenchmarkExecutionService();

        @Test
        @DisplayName("In-memory benchmark execution produces measurable throughput and P50/P90/P95/P99 latency percentiles")
        void testBenchmarkExecutionCalculatesPercentiles() {
            BenchmarkResult result = benchmarkService.benchmarkJsonSerialization(200, 4);

            assertThat(result.getWorkloadName()).isEqualTo("JSON_OUTBOX_SERIALIZATION");
            assertThat(result.getTotalOperations()).isEqualTo(200);
            assertThat(result.getThroughputOpsPerSec()).isGreaterThan(0.0);
            assertThat(result.getP50LatencyMs()).isGreaterThanOrEqualTo(0.0);
            assertThat(result.getP95LatencyMs()).isGreaterThanOrEqualTo(result.getP50LatencyMs());
            assertThat(result.getP99LatencyMs()).isGreaterThanOrEqualTo(result.getP95LatencyMs());
            assertThat(result.getErrorRatePercent()).isEqualTo(0.0);
            assertTrue(result.isMeetsSloThreshold());
        }

        @Test
        @DisplayName("SRE SLO error budget evaluation calculates SLI, remaining budget, and burn rate")
        void testSloErrorBudgetCalculation() {
            // Target SLO: 99.9% (allowable error fraction: 0.1% or 0.001)
            // 10,000 requests, 1 failed (error fraction: 0.0001)
            // Burn rate = 0.0001 / 0.001 = 0.1x budget speed
            SloEvaluator.SloEvaluationResult result = SloEvaluator.evaluate(
                    "User Authentication",
                    99.9,
                    9999,
                    1
            );

            assertThat(result.getCurrentSliPercent()).isEqualTo(99.99);
            assertThat(result.getTargetSloPercent()).isEqualTo(99.9);
            assertThat(result.getErrorBudgetBurnRate()).isLessThan(1.0);
            assertFalse(result.isInBreach());
            assertFalse(result.isBudgetExhausted());
            assertThat(result.getRemainingErrorBudgetPercent()).isGreaterThan(89.0);
        }
    }

    @Nested
    @DisplayName("6. Database Safety Gate & Host Port 5432 Protection")
    class DatabaseSafetyGateTests {

        @Test
        @DisplayName("Host port 5432 on localhost/127.0.0.1 and hyrrapp DB names are blocked by the safety gate")
        void testPort5432SafetyGate() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp_services"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://remote-host:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://remote-host:5433/hyrrapp"));

            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5433/hyrrapp_isolated_test"));
            assertFalse(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:h2:mem:hyrrapp_test"));
        }
    }
}
