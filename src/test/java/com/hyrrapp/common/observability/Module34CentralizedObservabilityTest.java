package com.hyrrapp.common.observability;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.observability.alert.*;
import com.hyrrapp.common.observability.controller.ObservabilityDashboardController;
import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.health.HyrrAppLivenessProbeIndicator;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.metrics.HttpRequestObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.UriTemplateNormalizer;
import com.hyrrapp.common.observability.tracing.*;
import com.hyrrapp.config.HyrrappObservabilityProperties;
import com.hyrrapp.config.redis.CacheService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.ResponseEntity;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * MODULE 34 VERIFICATION TEST SUITE
 *
 * Centralized Observability, Distributed Tracing, Metrics, Logs, Correlation IDs & Alerting
 */
@DisplayName("Module 34 — Centralized Observability & Telemetry Suite")
class Module34CentralizedObservabilityTest {

    private InMemorySpanExporter spanExporter;
    private DefaultTracer tracer;
    private MeterRegistry meterRegistry;
    private HttpRequestObservabilityMetrics httpMetrics;
    private AlertEvaluationEngine alertEngine;

    @BeforeEach
    void setUp() {
        spanExporter = new InMemorySpanExporter(500);
        TracingProperties tracingProps = new TracingProperties();
        tracingProps.setEnabled(true);
        tracingProps.setSampleRate(1.0);
        tracingProps.setExporterType("in-memory");
        tracingProps.setInMemoryCapacity(500);

        tracer = new DefaultTracer(tracingProps, spanExporter);
        meterRegistry = new SimpleMeterRegistry();
        httpMetrics = new HttpRequestObservabilityMetrics(meterRegistry);
        alertEngine = new AlertEvaluationEngine();
    }

    // =========================================================================
    // 1. W3C DISTRIBUTED TRACING & CORRELATION CONTEXT
    // =========================================================================
    @Nested
    @DisplayName("1. W3C Distributed Tracing & Span Lifecycle")
    class DistributedTracingTests {

        @Test
        @DisplayName("Should generate valid W3C traceparent header and parse child contexts")
        void testW3CTraceContextPropagation() {
            String sampleTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";
            String sampleSpanId = "00f067aa0ba902b7";
            String validTraceparent = "00-" + sampleTraceId + "-" + sampleSpanId + "-01";

            W3CTraceContext parsed = W3CTraceContext.parseOrGenerate(validTraceparent);
            assertThat(parsed.isParsedFromHeader()).isTrue();
            assertThat(parsed.getTraceId()).isEqualTo(sampleTraceId);
            assertThat(parsed.getParentSpanId()).isEqualTo(sampleSpanId);
            assertThat(parsed.getSpanId()).isNotBlank();
            assertThat(parsed.toTraceparentHeader()).startsWith("00-" + sampleTraceId);

            // Create child traceparent
            W3CTraceContext child = parsed.createChildSpan();
            assertThat(child.getTraceId()).isEqualTo(sampleTraceId);
            assertThat(child.getParentSpanId()).isEqualTo(parsed.getSpanId());
            assertThat(child.toTraceparentHeader()).startsWith("00-" + sampleTraceId);
        }

        @Test
        @DisplayName("Should start and end spans, record attributes, and export into InMemorySpanExporter")
        void testSpanCreationAndExport() {
            TraceSpan span = tracer.startSpan("GET /api/v1/jobs/{id}", SpanKind.SERVER);
            assertThat(span.getTraceId()).isNotBlank();
            assertThat(span.getSpanId()).isNotBlank();
            assertThat(span.getName()).isEqualTo("GET /api/v1/jobs/{id}");

            span.setAttribute("http.method", "GET");
            span.setAttribute("http.status_code", 200);
            span.addEvent("database_query_executed", Map.of("query.duration_ms", 12));
            tracer.endSpan(span);

            List<TraceSpan> finished = spanExporter.getFinishedSpans();
            assertThat(finished).hasSize(1);

            TraceSpan recorded = finished.get(0);
            assertThat(recorded.getName()).isEqualTo("GET /api/v1/jobs/{id}");
            assertThat(recorded.getStatus()).isEqualTo(SpanStatus.OK);
            assertThat(recorded.getAttributes()).containsEntry("http.method", "GET");
            assertThat(recorded.getEvents()).hasSize(1);
            assertThat(recorded.getDurationMs()).isGreaterThanOrEqualTo(0);
        }

        @Test
        @DisplayName("Should query spans by traceId and by span name")
        void testSpanQuerying() {
            TraceSpan s1 = tracer.startSpan("POST /api/v1/applications");
            tracer.endSpan(s1);

            TraceSpan s2 = tracer.startSpan("GET /api/v1/recommendations");
            tracer.endSpan(s2);

            List<TraceSpan> appSpans = spanExporter.findSpansByName("POST /api/v1/applications");
            assertThat(appSpans).hasSize(1);

            List<TraceSpan> byTrace = spanExporter.findSpansByTraceId(s2.getTraceId());
            assertThat(byTrace).hasSize(1);
            assertThat(byTrace.get(0).getName()).isEqualTo("GET /api/v1/recommendations");
        }
    }

    // =========================================================================
    // 2. SENSITIVE DATA REDACTION & LEAK PREVENTION
    // =========================================================================
    @Nested
    @DisplayName("2. Sensitive Data Redaction Guardrails")
    class SensitiveDataRedactionTests {

        @Test
        @DisplayName("Should redact passwords, Bearer tokens, secrets, and OTPs")
        void testCredentialRedaction() {
            String sample = "{\"user\":\"admin\",\"password\":\"P@ssw0rd123!\",\"apiKey\":\"sk-live-9923847\"}";
            String redacted = SensitiveDataRedactor.redact(sample);

            assertThat(redacted).doesNotContain("P@ssw0rd123!");
            assertThat(redacted).doesNotContain("sk-live-9923847");
            assertThat(redacted).contains("[REDACTED]");
        }

        @Test
        @DisplayName("Should redact Bearer JWTs and Authorization headers")
        void testJwtBearerRedaction() {
            String logMsg = "Incoming request with Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.c2VjcmV0";
            String redacted = SensitiveDataRedactor.redact(logMsg);

            assertThat(redacted).doesNotContain("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9");
            assertThat(redacted).contains("[REDACTED]");
        }

        @Test
        @DisplayName("Should redact credit cards and CVVs")
        void testPaymentDataRedaction() {
            String paymentLog = "Card: 4532015897451234, cvv: 892";
            String redacted = SensitiveDataRedactor.redact(paymentLog);

            assertThat(redacted).doesNotContain("4532015897451234");
            assertThat(redacted).doesNotContain("892");
            assertThat(redacted).contains("[REDACTED]");
        }

        @Test
        @DisplayName("Should mask email addresses for privacy compliance")
        void testEmailMasking() {
            String masked = SensitiveDataRedactor.maskEmail("john.doe@company.com");
            assertThat(masked).isEqualTo("j***@company.com");
        }

        @Test
        @DisplayName("Should sanitize database exception messages to prevent internal leakage")
        void testDatabaseExceptionSanitization() {
            String rawDbError = "org.postgresql.util.PSQLException: Connection to localhost:5432 refused";
            String sanitized = SensitiveDataRedactor.sanitizeExceptionMessage(rawDbError);
            assertThat(sanitized).doesNotContain("PSQLException");
        }
    }

    // =========================================================================
    // 3. LOW-CARDINALITY ROUTE TEMPLATES & METRICS
    // =========================================================================
    @Nested
    @DisplayName("3. Low-Cardinality Metric Normalization")
    class MetricCardinalityTests {

        @Test
        @DisplayName("Should normalize numeric IDs and UUIDs into low-cardinality URI templates")
        void testUriTemplateNormalization() {
            String uriWithNumericId = "/api/v1/jobs/1042/applications/882";
            String normalized1 = UriTemplateNormalizer.normalizeUri(uriWithNumericId);
            assertThat(normalized1).isEqualTo("/api/v1/jobs/{id}/applications/{id}");

            String uriWithUuid = "/api/v1/documents/f47ac10b-58cc-4372-a567-0e02b2c3d479/download";
            String normalized2 = UriTemplateNormalizer.normalizeUri(uriWithUuid);
            assertThat(normalized2).isEqualTo("/api/v1/documents/{uuid}/download");
        }

        @Test
        @DisplayName("Should record request counts, errors, and latencies in MeterRegistry")
        void testHttpMetricsRecording() {
            httpMetrics.recordHttpRequest("GET", "/api/v1/jobs/500", 200, Duration.ofMillis(45));
            httpMetrics.recordHttpRequest("POST", "/api/v1/applications/200", 400, Duration.ofMillis(120));

            var count = meterRegistry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_REQUESTS_TOTAL).counter();
            assertThat(count).isNotNull();

            var errSearch = meterRegistry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_ERRORS_TOTAL).counter();
            assertThat(errSearch).isNotNull();
            assertThat(errSearch.count()).isEqualTo(1.0);
        }
    }

    // =========================================================================
    // 4. ALERT EVALUATION ENGINE & SLO RULES
    // =========================================================================
    @Nested
    @DisplayName("4. Alert Evaluation Engine")
    class AlertEvaluationTests {

        @Test
        @DisplayName("Should have standard rules seeded (SLO burn, DB pool, P95 latency, Redis fallback)")
        void testStandardRulesSeeded() {
            List<AlertRule> rules = alertEngine.getRegisteredRules();
            assertThat(rules).hasSizeGreaterThanOrEqualTo(4);

            assertThat(rules).anyMatch(r -> r.getRuleName().equals("HirrAppSloBudgetFastBurn") && r.getSeverity() == AlertSeverity.SEV_1_CRITICAL);
            assertThat(rules).anyMatch(r -> r.getRuleName().equals("HirrAppDatabasePoolSaturation") && r.getSeverity() == AlertSeverity.SEV_1_CRITICAL);
            assertThat(rules).anyMatch(r -> r.getRuleName().equals("HirrAppP95LatencyDegraded") && r.getSeverity() == AlertSeverity.SEV_2_MAJOR);
        }

        @Test
        @DisplayName("Should trigger FIRING alert when metric breaches threshold, and RESOLVE when normal")
        void testAlertTriggerAndResolveLifecycle() {
            // 1. Initial: no alerts firing
            assertThat(alertEngine.getActiveAlerts()).isEmpty();

            // 2. Breach database pool saturation (> 85%) with 92%
            Optional<AlertEvent> firingOpt = alertEngine.evaluateMetric("hyrrapp_db_pool_utilization_percent", 92.0);
            assertThat(firingOpt).isPresent();

            AlertEvent firing = firingOpt.get();
            assertThat(firing.getRuleName()).isEqualTo("HirrAppDatabasePoolSaturation");
            assertThat(firing.getStatus()).isEqualTo("FIRING");
            assertThat(firing.getSeverity()).isEqualTo(AlertSeverity.SEV_1_CRITICAL);
            assertThat(alertEngine.getActiveAlerts()).hasSize(1);

            // 3. Metric recovers to 40% (< 85%)
            Optional<AlertEvent> resolvedOpt = alertEngine.evaluateMetric("hyrrapp_db_pool_utilization_percent", 40.0);
            assertThat(resolvedOpt).isPresent();

            AlertEvent resolved = resolvedOpt.get();
            assertThat(resolved.getStatus()).isEqualTo("RESOLVED");
            assertThat(resolved.getResolvedAt()).isNotNull();
            assertThat(alertEngine.getActiveAlerts()).isEmpty();
            assertThat(alertEngine.getAlertHistory()).isNotEmpty();
        }
    }

    // =========================================================================
    // 5. OBSERVABILITY HEALTH & REST DASHBOARD CONTROLLER
    // =========================================================================
    @Nested
    @DisplayName("5. Health Indicators & Observability REST Endpoints")
    class DashboardAndHealthTests {

        @Test
        @DisplayName("HyrrAppObservabilityHealthIndicator should evaluate DB and cache status cleanly")
        void testObservabilityHealthIndicator() {
            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
            @SuppressWarnings("unchecked")
            ObjectProvider<CacheService> cacheProvider = mock(ObjectProvider.class);

            HyrrappObservabilityProperties props = new HyrrappObservabilityProperties();
            HyrrAppObservabilityHealthIndicator healthIndicator = new HyrrAppObservabilityHealthIndicator(
                    dsProvider, cacheProvider, props
            );

            Health health = healthIndicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsKeys("databaseConnectivity", "cacheSubsystem", "w3cTracing");
        }

        @Test
        @DisplayName("HyrrAppLivenessProbeIndicator should report UP status with decoupled dependencies")
        void testLivenessProbe() {
            HyrrAppLivenessProbeIndicator liveness = new HyrrAppLivenessProbeIndicator();
            Health health = liveness.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsEntry("probe", "KUBERNETES_LIVENESS");
            assertThat(health.getDetails()).containsEntry("dependencyDecoupled", true);
        }

        @Test
        @DisplayName("ObservabilityDashboardController should provide aggregated health, metrics, traces, and redaction test")
        void testObservabilityDashboardController() {
            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
            @SuppressWarnings("unchecked")
            ObjectProvider<CacheService> cacheProvider = mock(ObjectProvider.class);
            @SuppressWarnings("unchecked")
            ObjectProvider<com.hyrrapp.modules.automation.repository.OutboxEventRepository> outboxProvider = mock(ObjectProvider.class);

            HyrrappObservabilityProperties props = new HyrrappObservabilityProperties();
            HyrrAppObservabilityHealthIndicator healthIndicator = new HyrrAppObservabilityHealthIndicator(
                    dsProvider, cacheProvider, props
            );

            ObservabilityDashboardController controller = new ObservabilityDashboardController(
                    healthIndicator, alertEngine, tracer, httpMetrics, dsProvider, outboxProvider
            );

            // 1. Health Summary
            ResponseEntity<ApiResponse<ObservabilityHealthSummaryDto>> healthResp = controller.getHealthSummary();
            assertThat(healthResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(healthResp.getBody().getData().getStatus()).isEqualTo("UP");

            // 2. Metrics Summary
            httpMetrics.recordHttpRequest("GET", "/api/v1/jobs", 200, Duration.ofMillis(25));
            ResponseEntity<ApiResponse<ObservabilityMetricsSummaryDto>> metricsResp = controller.getMetricsSummary();
            assertThat(metricsResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(metricsResp.getBody().getData().getHttpRequestsTotal()).isGreaterThanOrEqualTo(1);

            // 3. Recent Traces
            TraceSpan span = tracer.startSpan("GET /api/v1/candidates");
            tracer.endSpan(span);
            ResponseEntity<ApiResponse<List<TraceSpanSummaryDto>>> tracesResp = controller.getRecentTraces(null, null, null, null, 10);
            assertThat(tracesResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(tracesResp.getBody().getData()).isNotEmpty();

            // 4. Redaction Sandbox Endpoint
            RedactionTestRequest redactReq = new RedactionTestRequest("Diagnostic log: password=MySecret123&otp=888123");
            ResponseEntity<ApiResponse<RedactionTestResponse>> redactResp = controller.testRedaction(redactReq);
            assertThat(redactResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(redactResp.getBody().getData().isRedactionDetected()).isTrue();
            assertThat(redactResp.getBody().getData().getRedacted()).doesNotContain("MySecret123");

            // 5. Alert Trigger and Query
            AlertEvaluationRequest alertReq = new AlertEvaluationRequest("hyrrapp_http_p95_latency_ms", 620.0);
            ResponseEntity<ApiResponse<AlertEvent>> alertResp = controller.evaluateMetricAlert(alertReq);
            assertThat(alertResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(alertResp.getBody().getData().getStatus()).isEqualTo("FIRING");

            ResponseEntity<ApiResponse<List<AlertEvent>>> activeResp = controller.getActiveAlerts();
            assertThat(activeResp.getBody().getData()).hasSize(1);
        }
    }
}
