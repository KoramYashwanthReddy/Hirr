package com.hyrrapp.notification.observability;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.observability.alert.*;
import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.metrics.HttpRequestObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.UriTemplateNormalizer;
import com.hyrrapp.common.observability.tracing.*;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.config.NotificationRetentionProperties;
import com.hyrrapp.notification.controller.AdminNotificationObservabilityController;
import com.hyrrapp.notification.health.NotificationDeliveryHealthIndicator;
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
import java.sql.Connection;
import java.time.Duration;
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
@DisplayName("Module 34 — Notification Observability & Telemetry Suite")
class Module34CentralizedObservabilityAndTelemetryTest {

    private InMemorySpanExporter spanExporter;
    private DefaultTracer tracer;
    private MeterRegistry meterRegistry;
    private NotificationObservabilityMetrics notificationMetrics;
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
        notificationMetrics = new NotificationObservabilityMetrics(meterRegistry);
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
            TraceSpan span = tracer.startSpan("DISPATCH notification.email", SpanKind.PRODUCER);
            assertThat(span.getTraceId()).isNotBlank();
            assertThat(span.getSpanId()).isNotBlank();
            assertThat(span.getName()).isEqualTo("DISPATCH notification.email");

            span.setAttribute("notification.channel", "EMAIL");
            span.setAttribute("notification.priority", "HIGH");
            span.addEvent("provider_request_sent", Map.of("provider", "SENDGRID"));
            tracer.endSpan(span);

            List<TraceSpan> finished = spanExporter.getFinishedSpans();
            assertThat(finished).hasSize(1);

            TraceSpan recorded = finished.get(0);
            assertThat(recorded.getName()).isEqualTo("DISPATCH notification.email");
            assertThat(recorded.getStatus()).isEqualTo(SpanStatus.OK);
            assertThat(recorded.getAttributes()).containsEntry("notification.channel", "EMAIL");
            assertThat(recorded.getEvents()).hasSize(1);
            assertThat(recorded.getDurationMs()).isGreaterThanOrEqualTo(0);
        }

        @Test
        @DisplayName("Should query spans by traceId and by span name")
        void testSpanQuerying() {
            TraceSpan s1 = tracer.startSpan("CREATE /api/v1/notifications");
            tracer.endSpan(s1);

            TraceSpan s2 = tracer.startSpan("PROCESS event.interview_scheduled");
            tracer.endSpan(s2);

            List<TraceSpan> notifSpans = spanExporter.findSpansByName("CREATE /api/v1/notifications");
            assertThat(notifSpans).hasSize(1);

            List<TraceSpan> byTrace = spanExporter.findSpansByTraceId(s2.getTraceId());
            assertThat(byTrace).hasSize(1);
            assertThat(byTrace.get(0).getName()).isEqualTo("PROCESS event.interview_scheduled");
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
            assertThat(sanitized).contains("A database operation failed");
        }
    }

    // =========================================================================
    // 3. LOW-CARDINALITY ROUTE TEMPLATES & NOTIFICATION METRICS
    // =========================================================================
    @Nested
    @DisplayName("3. Low-Cardinality Metric Normalization")
    class MetricCardinalityTests {

        @Test
        @DisplayName("Should normalize numeric IDs and UUIDs into low-cardinality URI templates")
        void testUriTemplateNormalization() {
            String uriWithNumericId = "/api/v1/notifications/1042/read";
            String normalized1 = UriTemplateNormalizer.normalizeUri(uriWithNumericId);
            assertThat(normalized1).isEqualTo("/api/v1/notifications/{id}/read");

            String uriWithUuid = "/api/v1/documents/f47ac10b-58cc-4372-a567-0e02b2c3d479/download";
            String normalized2 = UriTemplateNormalizer.normalizeUri(uriWithUuid);
            assertThat(normalized2).isEqualTo("/api/v1/documents/{uuid}/download");
        }

        @Test
        @DisplayName("Should record notification processing counters and latencies in MeterRegistry")
        void testNotificationMetricsRecording() {
            notificationMetrics.recordNotificationAccepted("APPLICATION_CREATED", "EMAIL", "HIGH");
            notificationMetrics.recordNotificationProcessed("EMAIL", "SUCCESS", Duration.ofMillis(45));
            notificationMetrics.recordNotificationSuppressed("EMAIL", "UNSUBSCRIBED");
            notificationMetrics.recordDuplicateEvent("INTERVIEW_SCHEDULED");
            notificationMetrics.recordNotificationRetried("EMAIL");
            notificationMetrics.recordEmailDelivery("SENDGRID", "SUCCESS", Duration.ofMillis(120));
            notificationMetrics.recordEventConsumed("APPLICATION_SUBMITTED", "SUCCESS", Duration.ofMillis(15));
            notificationMetrics.recordAutomationExecution("DOMAIN_EVENT", "COMPLETED", Duration.ofMillis(8));

            var accepted = meterRegistry.find(NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_ACCEPTED).counter();
            assertThat(accepted).isNotNull();
            assertThat(accepted.count()).isEqualTo(1.0);

            var processed = meterRegistry.find(NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_PROCESSED).counter();
            assertThat(processed).isNotNull();
            assertThat(processed.count()).isEqualTo(1.0);

            var suppressed = meterRegistry.find(NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_SUPPRESSED).counter();
            assertThat(suppressed).isNotNull();
            assertThat(suppressed.count()).isEqualTo(1.0);

            var duplicates = meterRegistry.find(NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_DUPLICATES).counter();
            assertThat(duplicates).isNotNull();
            assertThat(duplicates.count()).isEqualTo(1.0);

            var retried = meterRegistry.find(NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_RETRIED).counter();
            assertThat(retried).isNotNull();
            assertThat(retried.count()).isEqualTo(1.0);

            var emailAttempts = meterRegistry.find(NotificationObservabilityMetrics.METRIC_EMAIL_ATTEMPTS).counter();
            assertThat(emailAttempts).isNotNull();
            assertThat(emailAttempts.count()).isEqualTo(1.0);
        }
    }

    // =========================================================================
    // 4. ALERT EVALUATION ENGINE & SLO RULES
    // =========================================================================
    @Nested
    @DisplayName("4. Alert Evaluation Engine")
    class AlertEvaluationTests {

        @Test
        @DisplayName("Should have standard rules seeded (SLO burn, DB pool, P95 latency)")
        void testStandardRulesSeeded() {
            List<AlertRule> rules = alertEngine.getRegisteredRules();
            assertThat(rules).hasSizeGreaterThanOrEqualTo(3);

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
        @DisplayName("NotificationDeliveryHealthIndicator should evaluate DB status and reporting cleanly")
        void testNotificationHealthIndicator() throws Exception {
            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
            DataSource dataSource = mock(DataSource.class);
            Connection connection = mock(Connection.class);
            when(dsProvider.getIfAvailable()).thenReturn(dataSource);
            when(dataSource.getConnection()).thenReturn(connection);
            when(connection.isValid(anyInt())).thenReturn(true);

            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationDeliveryHealthIndicator healthIndicator = new NotificationDeliveryHealthIndicator(
                    dsProvider, emailProps, retentionProps
            );

            Health health = healthIndicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsKeys("databaseConnectivity", "serviceName", "w3cTracing", "metricsCollection");
            assertThat(health.getDetails().get("databaseConnectivity")).isEqualTo("UP");
        }

        @Test
        @DisplayName("AdminNotificationObservabilityController should provide aggregated health, metrics, traces, and redaction sandbox")
        void testAdminObservabilityController() throws Exception {
            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
            NotificationEmailProperties emailProps = new NotificationEmailProperties();
            NotificationRetentionProperties retentionProps = new NotificationRetentionProperties();

            NotificationDeliveryHealthIndicator healthIndicator = new NotificationDeliveryHealthIndicator(
                    dsProvider, emailProps, retentionProps
            );

            AdminNotificationObservabilityController controller = new AdminNotificationObservabilityController(
                    healthIndicator, notificationMetrics, alertEngine, tracer
            );

            // 1. Health Summary
            ResponseEntity<ApiResponse<ObservabilityHealthSummaryDto>> healthResp = controller.getHealthSummary();
            assertThat(healthResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(healthResp.getBody().getData().getStatus()).isEqualTo("UP");
            assertThat(healthResp.getBody().getData().getTracingStatus()).isEqualTo("READY");
            assertThat(healthResp.getBody().getData().getDetails()).containsKeys("databaseConnectivity", "serviceName", "w3cTracing", "metricsCollection");

            // 2. Metrics Summary
            notificationMetrics.recordNotificationAccepted("APPLICATION_CREATED", "EMAIL", "HIGH");
            ResponseEntity<ApiResponse<Map<String, Object>>> metricsResp = controller.getMetricsSnapshot();
            assertThat(metricsResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(metricsResp.getBody().getData()).containsKey(NotificationObservabilityMetrics.METRIC_NOTIFICATIONS_ACCEPTED);

            // 3. Recent Traces
            TraceSpan span = tracer.startSpan("CREATE /api/v1/notifications");
            tracer.endSpan(span);
            ResponseEntity<ApiResponse<List<TraceSpanSummaryDto>>> tracesResp = controller.getRecentTraces(null, null, 10);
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

            ResponseEntity<ApiResponse<Map<String, Object>>> alertsOverviewResp = controller.getAlertsOverview();
            assertThat(alertsOverviewResp.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat((List<?>) alertsOverviewResp.getBody().getData().get("activeAlerts")).isNotEmpty();
        }
    }
}
