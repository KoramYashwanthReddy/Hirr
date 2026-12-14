package com.hyrrapp.common.communication;

import com.hyrrapp.common.communication.resilience.Bulkhead;
import com.hyrrapp.common.communication.resilience.BulkheadFullException;
import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerConfig;
import com.hyrrapp.common.communication.resilience.CircuitBreakerOpenException;
import com.hyrrapp.common.communication.resilience.CircuitBreakerRegistry;
import com.hyrrapp.common.communication.resilience.CircuitState;
import com.hyrrapp.common.communication.resilience.ResilientInternalExecutor;
import com.hyrrapp.common.communication.resilience.RetryPolicy;
import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 06 Guardrail: Service Discovery, Configuration & Resilience Tests")
public class Module06ResilienceAndDiscoveryGuardrailTest {

    private InternalServiceProperties properties;
    private MockEnvironment environment;
    private SimpleMeterRegistry meterRegistry;
    private InternalCommunicationMetrics metrics;
    private InternalServiceEndpointResolver resolver;

    @BeforeEach
    void setUp() {
        properties = new InternalServiceProperties();
        properties.setInternalServiceKey("module06-internal-hmac-fixture-key");
        environment = new MockEnvironment();
        meterRegistry = new SimpleMeterRegistry();
        metrics = new InternalCommunicationMetrics(meterRegistry);
        resolver = new InternalServiceEndpointResolver(properties, environment, metrics);
    }

    // --- Phase 3 & 4: Service Discovery and Anti-SSRF Resolution Tests ---

    @Test
    @DisplayName("Canonical service names resolve to local development default")
    void testCanonicalServiceResolutionLocal() {
        String billingUrl = resolver.resolveEndpoint("billing");
        assertThat(billingUrl).isEqualTo("http://localhost:8080");

        String notificationUrl = resolver.resolveEndpoint("notification");
        assertThat(notificationUrl).isEqualTo("http://localhost:8080");
    }

    @Test
    @DisplayName("Service aliases normalize correctly to canonical names")
    void testServiceAliasesNormalize() {
        environment.setActiveProfiles("prod");

        String url1 = resolver.resolveEndpoint("hyrrapp-billing");
        assertThat(url1).isEqualTo("http://hirrapp-billing:8080");

        String url2 = resolver.resolveEndpoint("hirrapp-notification");
        assertThat(url2).isEqualTo("http://hirrapp-notification:8080");

        String url3 = resolver.resolveEndpoint("hyrrapp-monolith");
        assertThat(url3).isEqualTo("http://hirrapp-monolith:8080");
    }

    @Test
    @DisplayName("Explicitly configured endpoints take highest precedence")
    void testExplicitConfigurationPrecedence() {
        environment.setActiveProfiles("prod");
        InternalServiceProperties.ServiceEndpointConfig custom = new InternalServiceProperties.ServiceEndpointConfig();
        custom.setBaseUrl("https://billing.internal.hyrrapp.io:8443/");
        properties.getEndpoints().put("billing", custom);

        String url = resolver.resolveEndpoint("billing");
        assertThat(url).isEqualTo("https://billing.internal.hyrrapp.io:8443");
    }

    @Test
    @DisplayName("Anti-SSRF rejects malicious service identifiers with path traversal or control chars")
    void testAntiSsrfRejection() {
        assertThatThrownBy(() -> resolver.resolveEndpoint("../../etc/passwd"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("anti-SSRF");

        assertThatThrownBy(() -> resolver.resolveEndpoint("evil.com:8080/steal"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("anti-SSRF");

        assertThatThrownBy(() -> resolver.resolveEndpoint("billing;rm -rf /"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("anti-SSRF");

        assertThatThrownBy(() -> resolver.resolveEndpoint(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    @DisplayName("Unapproved arbitrary service name is rejected and metric is recorded")
    void testUnapprovedServiceRejection() {
        assertThatThrownBy(() -> resolver.resolveEndpoint("unauthorized-crypto-miner"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unapproved");

        Counter failureCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_DISCOVERY_RESOLUTION_FAILURES).counter();
        assertThat(failureCounter).isNotNull();
        assertThat(failureCounter.count()).isGreaterThanOrEqualTo(1.0);
    }

    // --- Phase 4: Configuration Validation and Security Tests ---

    @Test
    @DisplayName("Valid configuration passes validation")
    void testValidConfiguration() {
        properties.validateConfiguration();
        assertThat(properties.getLocalServiceName()).isEqualTo("hirrapp-monolith");
    }

    @Test
    @DisplayName("Negative or zero timeout throws IllegalStateException")
    void testNegativeTimeoutFails() {
        properties.setDefaultConnectTimeoutMs(0);
        assertThatThrownBy(() -> properties.validateConfiguration())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("defaultConnectTimeoutMs must be positive");
    }

    @Test
    @DisplayName("Weak internalServiceKey (< 16 chars) throws IllegalStateException")
    void testWeakServiceKeyFails() {
        properties.setInternalServiceKey("short-key");
        assertThatThrownBy(() -> properties.validateConfiguration())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("internalServiceKey must be configured and have a minimum length of 16 characters");
    }

    // --- Phase 5: Resilient HTTP Retries, Circuit Breaker, and Bulkhead Tests ---

    @Test
    @DisplayName("Retry policy retries idempotent GET requests on transient 503 error up to limit")
    void testIdempotentGetRetriedOn503() {
        RetryPolicy retryPolicy = RetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoff(Duration.ofMillis(10))
                .maxBackoff(Duration.ofMillis(20))
                .build();

        AtomicInteger calls = new AtomicInteger(0);

        assertThatThrownBy(() -> retryPolicy.executeWithRetry("gateway", "billing", HttpMethod.GET, false, () -> {
            calls.incrementAndGet();
            throw new InternalServiceException("billing", HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE", "c-123", "Service down");
        }, metrics)).isInstanceOf(InternalServiceException.class);

        assertThat(calls.get()).isEqualTo(3);

        Counter retryCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_INTERNAL_RETRIES).counter();
        assertThat(retryCounter).isNotNull();
        assertThat(retryCounter.count()).isEqualTo(2.0);
    }

    @Test
    @DisplayName("Retry policy NEVER retries 4xx client errors")
    void test4xxClientErrorNotRetried() {
        RetryPolicy retryPolicy = RetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoff(Duration.ofMillis(10))
                .build();

        AtomicInteger calls = new AtomicInteger(0);

        assertThatThrownBy(() -> retryPolicy.executeWithRetry("gateway", "billing", HttpMethod.GET, false, () -> {
            calls.incrementAndGet();
            throw new InternalServiceException("billing", HttpStatus.NOT_FOUND, "NOT_FOUND", "c-404", "Plan not found");
        }, metrics)).isInstanceOf(InternalServiceException.class);

        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Retry policy NEVER retries non-idempotent POST requests without idempotency key")
    void testPostWithoutIdempotencyKeyNotRetried() {
        RetryPolicy retryPolicy = RetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoff(Duration.ofMillis(10))
                .build();

        AtomicInteger calls = new AtomicInteger(0);

        assertThatThrownBy(() -> retryPolicy.executeWithRetry("gateway", "billing", HttpMethod.POST, false, () -> {
            calls.incrementAndGet();
            throw new InternalServiceException("billing", HttpStatus.SERVICE_UNAVAILABLE, "UNAVAILABLE", "c-503", "Service down");
        }, metrics)).isInstanceOf(InternalServiceException.class);

        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Retry policy retries POST request when explicit idempotency key is present")
    void testPostWithIdempotencyKeyRetried() {
        RetryPolicy retryPolicy = RetryPolicy.builder()
                .maxAttempts(3)
                .initialBackoff(Duration.ofMillis(10))
                .maxBackoff(Duration.ofMillis(20))
                .build();

        AtomicInteger calls = new AtomicInteger(0);

        assertThatThrownBy(() -> retryPolicy.executeWithRetry("gateway", "billing", HttpMethod.POST, true, () -> {
            calls.incrementAndGet();
            throw new InternalServiceException("billing", HttpStatus.BAD_GATEWAY, "BAD_GATEWAY", "c-502", "Bad gateway");
        }, metrics)).isInstanceOf(InternalServiceException.class);

        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    @DisplayName("Circuit breaker transitions CLOSED -> OPEN after consecutive threshold failures")
    void testCircuitBreakerTripping() {
        CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                .failureThreshold(3)
                .openDuration(Duration.ofMinutes(5))
                .halfOpenPermits(2)
                .build();

        CircuitBreaker cb = new CircuitBreaker("billing", config);
        assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

        cb.onFailure(new IOException("Connection reset"));
        cb.onFailure(new IOException("Connection timeout"));
        assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);

        cb.onFailure(new IOException("Connect exception"));
        assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

        assertThatThrownBy(() -> cb.execute(() -> "should not run"))
                .isInstanceOf(CircuitBreakerOpenException.class)
                .hasMessageContaining("billing")
                .hasMessageContaining("OPEN");

        assertThat(cb.getRejectedCalls()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Circuit breaker does not trip on 4xx client errors")
    void testCircuitBreakerIgnores4xx() {
        CircuitBreakerConfig config = CircuitBreakerConfig.builder()
                .failureThreshold(2)
                .build();

        CircuitBreaker cb = new CircuitBreaker("jobs", config);

        cb.onFailure(new InternalServiceException("jobs", HttpStatus.NOT_FOUND, "NOT_FOUND", "corr", "Not found"));
        cb.onFailure(new InternalServiceException("jobs", HttpStatus.BAD_REQUEST, "BAD_REQUEST", "corr", "Bad payload"));
        cb.onFailure(new InternalServiceException("jobs", HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "corr", "Denied"));

        assertThat(cb.getState()).isEqualTo(CircuitState.CLOSED);
        assertThat(cb.getConsecutiveFailures()).isEqualTo(0);
    }

    @Test
    @DisplayName("Bulkhead limits concurrent executions and rejects overflow")
    void testBulkheadConcurrencyLimiter() throws Exception {
        Bulkhead bulkhead = new Bulkhead("billing", 2, Duration.ofMillis(50));
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch hold = new CountDownLatch(1);

        for (int i = 0; i < 2; i++) {
            pool.submit(() -> {
                bulkhead.execute(() -> {
                    ready.countDown();
                    try {
                        hold.await(2, TimeUnit.SECONDS);
                    } catch (InterruptedException ignored) {}
                    return null;
                });
            });
        }

        assertThat(ready.await(2, TimeUnit.SECONDS)).isTrue();

        assertThatThrownBy(() -> bulkhead.execute(() -> "overflow"))
                .isInstanceOf(BulkheadFullException.class)
                .hasMessageContaining("billing");

        hold.countDown();
        pool.shutdown();
    }

    @Test
    @DisplayName("ResilientInternalExecutor executes fallback when circuit breaker is OPEN")
    void testResilientExecutorFallback() {
        CircuitBreakerRegistry registry = new CircuitBreakerRegistry();
        CircuitBreaker cb = registry.getOrCreate("notification");

        for (int i = 0; i < 5; i++) {
            cb.onFailure(new IOException("Downstream dead"));
        }
        assertThat(cb.getState()).isEqualTo(CircuitState.OPEN);

        ResilientInternalExecutor executor = new ResilientInternalExecutor(registry, metrics);

        AtomicBoolean fallbackInvoked = new AtomicBoolean(false);
        String result = executor.execute("gateway", "notification", HttpMethod.GET, false,
                () -> "downstream result",
                () -> {
                    fallbackInvoked.set(true);
                    return "graceful fallback result";
                });

        assertThat(fallbackInvoked.get()).isTrue();
        assertThat(result).isEqualTo("graceful fallback result");
    }
}
