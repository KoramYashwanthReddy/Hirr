package com.hyrrapp.common.communication;

import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerOpenException;
import com.hyrrapp.common.communication.resilience.CircuitState;
import com.hyrrapp.common.communication.resilience.RetryPolicy;
import com.hyrrapp.common.observability.health.ServiceDependencyHealthIndicator;
import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.env.MockEnvironment;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Module 08 Specification Test: Service Discovery / Explicit Service Routing,
 * Health Checks, Liveness vs Readiness, and Failure Handling.
 */
@DisplayName("Module 08: Service Discovery, Routing & Health Management Tests")
public class Module08ServiceRoutingAndHealthCheckTest {

    private InternalServiceProperties properties;
    private MockEnvironment environment;
    private SimpleMeterRegistry meterRegistry;
    private InternalCommunicationMetrics metrics;
    private InternalServiceEndpointResolver resolver;

    @BeforeEach
    void setUp() {
        properties = new InternalServiceProperties();
        environment = new MockEnvironment();
        meterRegistry = new SimpleMeterRegistry();
        metrics = new InternalCommunicationMetrics(meterRegistry);
        resolver = new InternalServiceEndpointResolver(properties, environment, metrics);
    }

    // =========================================================================
    // 1. SERVICE INVENTORY AND EXPLICIT ROUTING
    // =========================================================================
    @Nested
    @DisplayName("1. Service Inventory and Explicit Routing")
    class ServiceInventoryAndRoutingTests {

        @Test
        @DisplayName("Only approved canonical services and aliases resolve successfully in local profile")
        void testApprovedServicesResolveInLocalProfile() {
            String billing = resolver.resolveEndpoint("billing");
            String jobs = resolver.resolveEndpoint("jobs");
            String company = resolver.resolveEndpoint("company");
            String gateway = resolver.resolveEndpoint("gateway");
            String monolith = resolver.resolveEndpoint("monolith");

            assertThat(billing).isEqualTo("http://localhost:8080");
            assertThat(jobs).isEqualTo("http://localhost:8080");
            assertThat(company).isEqualTo("http://localhost:8080");
            assertThat(gateway).isEqualTo("http://localhost:8080");
            assertThat(monolith).isEqualTo("http://localhost:8080");
        }

        @Test
        @DisplayName("Unapproved or fictitious service names are rejected with anti-SSRF / unapproved exception")
        void testFictitiousServicesRejected() {
            assertThatThrownBy(() -> resolver.resolveEndpoint("fictitious-external-registry"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("unapproved");

            assertThatThrownBy(() -> resolver.resolveEndpoint("crypto-miner-daemon"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("unapproved");

            double totalFailures = meterRegistry.find(InternalCommunicationMetrics.METRIC_DISCOVERY_RESOLUTION_FAILURES)
                    .counters()
                    .stream()
                    .mapToDouble(Counter::count)
                    .sum();
            assertThat(totalFailures).isGreaterThanOrEqualTo(2.0);
        }

        @Test
        @DisplayName("Platform DNS resolves canonical service names in production / container environment")
        void testPlatformDnsResolutionInProd() {
            environment.setActiveProfiles("prod");

            String billingUrl = resolver.resolveEndpoint("billing");
            String notificationUrl = resolver.resolveEndpoint("hyrrapp-notification");
            String jobsUrl = resolver.resolveEndpoint("hirrapp-jobs");

            assertThat(billingUrl).isEqualTo("http://hirrapp-billing:8080");
            assertThat(notificationUrl).isEqualTo("http://hirrapp-notification:8080");
            assertThat(jobsUrl).isEqualTo("http://hirrapp-jobs:8080");
        }

        @Test
        @DisplayName("Explicit property configuration takes precedence over platform DNS and local defaults")
        void testExplicitConfigurationPrecedence() {
            environment.setActiveProfiles("prod");

            InternalServiceProperties.ServiceEndpointConfig customConfig = new InternalServiceProperties.ServiceEndpointConfig();
            customConfig.setBaseUrl("https://k8s-billing.mesh.internal:9443/");
            properties.getEndpoints().put("billing", customConfig);

            String resolvedUrl = resolver.resolveEndpoint("billing");
            assertThat(resolvedUrl).isEqualTo("https://k8s-billing.mesh.internal:9443");
        }

        @Test
        @DisplayName("Anti-SSRF rejects malicious service targets with path traversal or control characters")
        void testAntiSsrfRejection() {
            assertThatThrownBy(() -> resolver.resolveEndpoint("../../../etc/shadow"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("anti-SSRF");

            assertThatThrownBy(() -> resolver.resolveEndpoint("169.254.169.254/metadata"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("anti-SSRF");

            assertThatThrownBy(() -> resolver.resolveEndpoint("billing\r\nInjected-Header: evil"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("anti-SSRF");
        }
    }

    // =========================================================================
    // 2. HEALTH CHECKS: LIVENESS VS READINESS & CREDENTIAL SANITIZATION
    // =========================================================================
    @Nested
    @DisplayName("2. Health Checks: Liveness vs Readiness & Credential Sanitization")
    class HealthCheckTests {

        @Test
        @DisplayName("ServiceDependencyHealthIndicator reports UP when authoritative DataSource is healthy")
        void testHealthyDataSourceReadiness() throws SQLException {
            DataSource mockDataSource = mock(DataSource.class);
            Connection mockConnection = mock(Connection.class);
            when(mockConnection.isValid(anyInt())).thenReturn(true);
            when(mockDataSource.getConnection()).thenReturn(mockConnection);

            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(mockDataSource);

            ServiceDependencyHealthIndicator indicator =
                    new ServiceDependencyHealthIndicator(provider, "hyrrapp-billing-service");

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            Map<String, Object> details = health.getDetails();
            assertThat(details.get("serviceName")).isEqualTo("hyrrapp-billing-service");
            assertThat(details.get("databaseConnectivity")).isEqualTo("UP");
            assertThat(details.get("sensitiveDataRedaction")).isEqualTo("ACTIVE");
            assertThat(details.get("requestCorrelation")).isEqualTo("ENABLED");
        }

        @Test
        @DisplayName("ServiceDependencyHealthIndicator reports DOWN for readiness when authoritative DataSource fails")
        void testFailingDataSourceReadiness() throws SQLException {
            DataSource mockDataSource = mock(DataSource.class);
            when(mockDataSource.getConnection()).thenThrow(new SQLException("Connection refused to database on port 5432"));

            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(mockDataSource);

            ServiceDependencyHealthIndicator indicator =
                    new ServiceDependencyHealthIndicator(provider, "hyrrapp-jobs-service");

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.DOWN);
            assertThat(health.getDetails().get("databaseConnectivity")).isEqualTo("DOWN");

            // Zero credential or topology leak
            assertThat(health.getDetails()).doesNotContainKey("error");
            assertThat(health.getDetails()).doesNotContainKey("password");
            assertThat(health.getDetails()).doesNotContainKey("username");
        }

        @Test
        @DisplayName("Stateless service without DataSource reports UP with databaseConnectivity: NOT_REQUIRED")
        void testStatelessServiceWithoutDataSource() {
            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(null);

            ServiceDependencyHealthIndicator indicator =
                    new ServiceDependencyHealthIndicator(provider, "hyrrapp-gateway");

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails().get("databaseConnectivity")).isEqualTo("NOT_REQUIRED");
            assertThat(health.getDetails().get("serviceName")).isEqualTo("hyrrapp-gateway");
        }

        @Test
        @DisplayName("Health details never expose secrets, passwords, tokens, or JDBC connection strings")
        void testHealthDetailsSanitization() {
            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(null);

            ServiceDependencyHealthIndicator indicator =
                    new ServiceDependencyHealthIndicator(provider, "hyrrapp-service");

            Health health = indicator.health();
            Map<String, Object> details = health.getDetails();

            for (Map.Entry<String, Object> entry : details.entrySet()) {
                String key = entry.getKey().toLowerCase();
                String val = String.valueOf(entry.getValue()).toLowerCase();

                assertThat(key)
                        .doesNotContain("password")
                        .doesNotContain("secret")
                        .doesNotContain("token")
                        .doesNotContain("credential");

                assertThat(val)
                        .doesNotContain("jdbc:")
                        .doesNotContain("postgres:")
                        .doesNotContain("bearer ")
                        .doesNotContain("password");
            }
        }
    }

    // =========================================================================
    // 3. FAILURE HANDLING & RESILIENCE
    // =========================================================================
    @Nested
    @DisplayName("3. Failure Handling & Resilience")
    class FailureHandlingTests {

        @Test
        @DisplayName("Circuit breaker trips to OPEN after consecutive failures and fast-fails without leaking internals")
        void testCircuitBreakerTripsAndProtectsService() {
            com.hyrrapp.common.communication.resilience.CircuitBreakerConfig config =
                    com.hyrrapp.common.communication.resilience.CircuitBreakerConfig.builder()
                            .failureThreshold(3)
                            .openDuration(Duration.ofMillis(200))
                            .build();

            CircuitBreaker circuitBreaker = new CircuitBreaker("billing", config);

            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.CLOSED);

            // Record 3 failures
            circuitBreaker.onFailure(new RuntimeException("Downstream timeout 1"));
            circuitBreaker.onFailure(new RuntimeException("Downstream timeout 2"));
            circuitBreaker.onFailure(new RuntimeException("Downstream timeout 3"));

            assertThat(circuitBreaker.getState()).isEqualTo(CircuitState.OPEN);

            assertThatThrownBy(circuitBreaker::acquirePermission)
                    .isInstanceOf(CircuitBreakerOpenException.class)
                    .hasMessageContaining("billing");
        }

        @Test
        @DisplayName("Retry policy retries idempotent GET requests on transient 503 up to max attempts")
        void testIdempotentRetryOnTransientOutage() {
            RetryPolicy retryPolicy = RetryPolicy.builder()
                    .maxAttempts(3)
                    .initialBackoff(Duration.ofMillis(5))
                    .maxBackoff(Duration.ofMillis(10))
                    .build();

            AtomicInteger calls = new AtomicInteger(0);

            assertThatThrownBy(() -> retryPolicy.executeWithRetry("gateway", "billing", HttpMethod.GET, false, () -> {
                calls.incrementAndGet();
                throw new InternalServiceException("billing", HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "c-trace-88", "Billing instance warming up");
            }, metrics)).isInstanceOf(InternalServiceException.class);

            assertThat(calls.get()).isEqualTo(3);
        }

        @Test
        @DisplayName("Retry policy never retries 4xx client errors")
        void testClientErrorsNeverRetried() {
            RetryPolicy retryPolicy = RetryPolicy.builder()
                    .maxAttempts(3)
                    .initialBackoff(Duration.ofMillis(5))
                    .build();

            AtomicInteger calls = new AtomicInteger(0);

            assertThatThrownBy(() -> retryPolicy.executeWithRetry("gateway", "jobs", HttpMethod.GET, false, () -> {
                calls.incrementAndGet();
                throw new InternalServiceException("jobs", HttpStatus.NOT_FOUND, "JOB_NOT_FOUND", "c-trace-404", "Job posting does not exist");
            }, metrics)).isInstanceOf(InternalServiceException.class);

            assertThat(calls.get()).isEqualTo(1);
        }
    }
}

