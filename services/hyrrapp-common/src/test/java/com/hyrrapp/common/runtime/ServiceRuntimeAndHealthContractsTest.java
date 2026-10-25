package com.hyrrapp.common.runtime;

import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.health.ServiceDependencyHealthIndicator;
import com.hyrrapp.config.CorrelationContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Module 08 Specification Test: Service Runtime Template, Health Contracts,
 * Actuator Security, Graceful Shutdown, and Correlation Standards.
 */
@DisplayName("Module 08: Service Runtime Template and Health Contracts Test")
public class ServiceRuntimeAndHealthContractsTest {

    // =========================================================================
    // 1. HEALTH CONTRACTS: LIVENESS, READINESS & SANITIZATION
    // =========================================================================
    @Nested
    @DisplayName("1. Health Contracts: Liveness, Readiness & Sanitization")
    class HealthContractsTests {

        @Test
        @DisplayName("ServiceDependencyHealthIndicator reports UP when authoritative DataSource is healthy")
        void testHealthyAuthoritativeDataSource() throws SQLException {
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
        void testFailingAuthoritativeDataSource() throws SQLException {
            DataSource mockDataSource = mock(DataSource.class);
            when(mockDataSource.getConnection()).thenThrow(new SQLException("Connection refused to database"));

            ObjectProvider<DataSource> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(mockDataSource);

            ServiceDependencyHealthIndicator indicator =
                    new ServiceDependencyHealthIndicator(provider, "hyrrapp-notification-service");

            Health health = indicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.DOWN);
            assertThat(health.getDetails().get("databaseConnectivity")).isEqualTo("DOWN");
            // Sensitive connection details must NOT be leaked
            assertThat(health.getDetails()).doesNotContainKey("error");
            assertThat(health.getDetails()).doesNotContainKey("password");
        }

        @Test
        @DisplayName("ServiceDependencyHealthIndicator reports UP with NOT_REQUIRED when service has no DataSource (e.g. Edge Gateway)")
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
        @DisplayName("Health details never expose database hostnames, usernames, passwords, or connection strings")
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

                assertThat(key).doesNotContain("password")
                        .doesNotContain("user")
                        .doesNotContain("secret")
                        .doesNotContain("url");

                assertThat(val).doesNotContain("jdbc:")
                        .doesNotContain("postgres:")
                        .doesNotContain("5432")
                        .doesNotContain("root")
                        .doesNotContain("admin");
            }
        }
    }

    // =========================================================================
    // 2. RUNTIME ACTUATOR & GRACEFUL SHUTDOWN CONFIGURATION
    // =========================================================================
    @Nested
    @DisplayName("2. Runtime Actuator & Graceful Shutdown Configuration")
    class RuntimeConfigurationTests {

        @Test
        @DisplayName("All application.yaml files configure graceful shutdown with 30s timeout")
        void testGracefulShutdownConfiguredAcrossServices() throws IOException {
            Path rootDir = Paths.get("").toAbsolutePath();
            List<Path> searchDirs = List.of(
                    rootDir.resolve("src/main/resources"),
                    rootDir.resolve("services")
            );

            for (Path dir : searchDirs) {
                if (Files.exists(dir)) {
                    try (Stream<Path> stream = Files.walk(dir)) {
                        List<Path> yamlFiles = stream
                                .filter(Files::isRegularFile)
                                .filter(p -> p.getFileName().toString().equals("application.yaml"))
                                .filter(p -> !p.toString().contains("target"))
                                .toList();

                        for (Path yamlFile : yamlFiles) {
                            String content = Files.readString(yamlFile);
                            assertThat(content)
                                    .withFailMessage("File %s must configure 'shutdown: graceful'", yamlFile)
                                    .contains("shutdown: graceful");
                            assertThat(content)
                                    .withFailMessage("File %s must configure 'timeout-per-shutdown-phase: 30s'", yamlFile)
                                    .contains("timeout-per-shutdown-phase: 30s");
                        }
                    }
                }
            }
        }

        @Test
        @DisplayName("Actuator web exposure is strictly restricted to health, info, and metrics")
        void testActuatorEndpointExposureRestricted() throws IOException {
            Path rootDir = Paths.get("").toAbsolutePath();
            List<Path> searchDirs = List.of(
                    rootDir.resolve("src/main/resources"),
                    rootDir.resolve("services")
            );

            for (Path dir : searchDirs) {
                if (Files.exists(dir)) {
                    try (Stream<Path> stream = Files.walk(dir)) {
                        List<Path> yamlFiles = stream
                                .filter(Files::isRegularFile)
                                .filter(p -> p.getFileName().toString().endsWith(".yaml") || p.getFileName().toString().endsWith(".yml"))
                                .filter(p -> !p.toString().contains("target"))
                                .toList();

                        for (Path yamlFile : yamlFiles) {
                            String content = Files.readString(yamlFile);
                            if (content.contains("management:")) {
                                // Must not expose all endpoints with '*'
                                assertThat(content)
                                        .withFailMessage("File %s must never expose wildcard '*' endpoints", yamlFile)
                                        .doesNotContain("include: \"*\"")
                                        .doesNotContain("include: '*';");
                                // Dangerous endpoints must not be exposed
                                assertThat(content)
                                        .withFailMessage("File %s must not expose heapdump or env", yamlFile)
                                        .doesNotContain("include: env")
                                        .doesNotContain("include: heapdump");
                            }
                        }
                    }
                }
            }
        }

        @Test
        @DisplayName("Production manifests configure show-details: when_authorized for health endpoints")
        void testProductionHealthDetailSecurity() throws IOException {
            Path rootDir = Paths.get("").toAbsolutePath();
            List<Path> searchDirs = List.of(
                    rootDir.resolve("src/main/resources"),
                    rootDir.resolve("services")
            );

            for (Path dir : searchDirs) {
                if (Files.exists(dir)) {
                    try (Stream<Path> stream = Files.walk(dir)) {
                        List<Path> prodYamls = stream
                                .filter(Files::isRegularFile)
                                .filter(p -> p.getFileName().toString().contains("prod"))
                                .filter(p -> !p.toString().contains("target"))
                                .toList();

                        for (Path prodYaml : prodYamls) {
                            String content = Files.readString(prodYaml);
                            if (content.contains("management:")) {
                                assertThat(content)
                                        .withFailMessage("Production manifest %s must configure 'show-details: when_authorized'", prodYaml)
                                        .contains("show-details: when_authorized");
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // 3. REQUEST CORRELATION & CONTEXT CLEANUP
    // =========================================================================
    @Nested
    @DisplayName("3. Request Correlation & Context Cleanup")
    class RequestCorrelationTests {

        @Test
        @DisplayName("CorrelationContext generates valid UUID when input is null or blank")
        void testGenerateCorrelationIdWhenMissing() {
            String generated1 = CorrelationContext.sanitizeOrGenerate(null);
            String generated2 = CorrelationContext.sanitizeOrGenerate("   ");

            assertThat(generated1).isNotBlank();
            assertThat(generated2).isNotBlank();
            assertThat(generated1).isNotEqualTo(generated2);
        }

        @Test
        @DisplayName("CorrelationContext preserves valid alphanumeric correlation ID")
        void testPreserveValidCorrelationId() {
            String incoming = "corr-req-888999-alpha-beta";
            String sanitized = CorrelationContext.sanitizeOrGenerate(incoming);
            assertThat(sanitized).isEqualTo(incoming);
        }

        @Test
        @DisplayName("CorrelationContext sanitizes dangerous injection characters")
        void testSanitizeInjectionCharacters() {
            String malicious = "id-123\r\nHeader-Injection: true<script>alert(1)</script>";
            String sanitized = CorrelationContext.sanitizeOrGenerate(malicious);

            assertThat(sanitized).doesNotContain("\r");
            assertThat(sanitized).doesNotContain("\n");
            assertThat(sanitized).doesNotContain("<script>");
            assertThat(sanitized).doesNotContain("Header-Injection");
        }

        @Test
        @DisplayName("W3CTraceContext correctly parses valid traceparent header")
        void testW3CTraceparentParsing() {
            String traceparent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
            W3CTraceContext context = W3CTraceContext.parseOrGenerate(traceparent);

            assertThat(context).isNotNull();
            assertThat(context.getTraceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
            assertThat(context.getParentSpanId()).isEqualTo("00f067aa0ba902b7");
            assertThat(context.getSpanId()).isNotBlank().hasSize(16);
            assertThat(context.isParsedFromHeader()).isTrue();
        }

        @Test
        @DisplayName("CorrelationContext clear removes MDC values preventing memory or thread context leaks")
        void testMdcContextCleanup() {
            CorrelationContext.setContext("request-uuid-101", "correlation-uuid-202", "trace-id-303", "span-id-404");
            MDC.put("clientIp", "127.0.0.1");

            assertThat(CorrelationContext.getCorrelationId()).isEqualTo("correlation-uuid-202");
            assertThat(MDC.get("correlationId")).isEqualTo("correlation-uuid-202");

            CorrelationContext.clear();
            MDC.clear();

            assertThat(CorrelationContext.getCorrelationId()).isEmpty();
            assertThat(MDC.get("correlationId")).isNull();
            assertThat(MDC.get("clientIp")).isNull();
        }
    }
}
