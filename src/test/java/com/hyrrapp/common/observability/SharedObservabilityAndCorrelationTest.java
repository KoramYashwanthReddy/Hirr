package com.hyrrapp.common.observability;

import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.observability.async.MdcTaskDecorator;
import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.metrics.HttpRequestObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.UriTemplateNormalizer;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.config.CorrelationFilter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@DisplayName("Module 12: Shared Observability and Request Correlation Foundation Test")
class SharedObservabilityAndCorrelationTest {

    @Autowired
    private CorrelationFilter correlationFilter;

    @Autowired
    private HttpRequestObservabilityMetrics httpRequestObservabilityMetrics;

    @Autowired
    private HyrrAppObservabilityHealthIndicator observabilityHealthIndicator;

    @BeforeEach
    void setUp() {
        CorrelationContext.clear();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        MDC.clear();
    }

    @Test
    @DisplayName("Module 12.1: Valid correlation and request IDs are accepted and propagated in headers")
    void testValidCorrelationAndRequestIdPreserved() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/jobs/search");
        request.addHeader(CorrelationContext.HEADER_REQUEST_ID, "req-valid-12345678");
        request.addHeader(CorrelationContext.HEADER_CORRELATION_ID, "corr-flow-87654321");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        correlationFilter.doFilter(request, response, chain);

        assertThat(response.getHeader(CorrelationContext.HEADER_REQUEST_ID)).isEqualTo("req-valid-12345678");
        assertThat(response.getHeader(CorrelationContext.HEADER_CORRELATION_ID)).isEqualTo("corr-flow-87654321");
        assertThat(response.getHeader(W3CTraceContext.HEADER_TRACEPARENT)).isNotNull();
    }

    @Test
    @DisplayName("Module 12.2: Missing correlation headers generate unpredictable safe UUIDs")
    void testMissingHeadersGeneratesValidUUIDs() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/health");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        correlationFilter.doFilter(request, response, chain);

        String generatedRequestId = response.getHeader(CorrelationContext.HEADER_REQUEST_ID);
        String generatedCorrelationId = response.getHeader(CorrelationContext.HEADER_CORRELATION_ID);

        assertThat(generatedRequestId).isNotBlank().hasSize(36);
        assertThat(generatedCorrelationId).isEqualTo(generatedRequestId);
        assertThat(response.getHeader(W3CTraceContext.HEADER_TRACEPARENT)).startsWith("00-");
    }

    @Test
    @DisplayName("Module 12.3: Malformed correlation ID is sanitized without injection")
    void testMalformedCorrelationIdIsSanitizedWithoutInjection() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        // Malicious header with CRLF injection and script attempt
        request.addHeader(CorrelationContext.HEADER_CORRELATION_ID, "bad-id\r\nSet-Cookie: stolen=true<script>");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        correlationFilter.doFilter(request, response, chain);

        String safeCorrelationId = response.getHeader(CorrelationContext.HEADER_CORRELATION_ID);
        assertThat(safeCorrelationId).doesNotContain("\r", "\n", "<script>", "Set-Cookie");
        assertThat(safeCorrelationId).hasSize(36); // Replaced with fresh UUID
    }

    @Test
    @DisplayName("Module 12.4: W3C Traceparent header parsing and child span generation")
    void testW3CTraceContextParsingAndSpanGeneration() {
        String incomingTraceparent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
        W3CTraceContext context = W3CTraceContext.parseOrGenerate(incomingTraceparent);

        assertThat(context.isParsedFromHeader()).isTrue();
        assertThat(context.getTraceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(context.getParentSpanId()).isEqualTo("00f067aa0ba902b7");
        assertThat(context.getSpanId()).isNotEqualTo("00f067aa0ba902b7").hasSize(16);
        assertThat(context.toTraceparentHeader()).startsWith("00-4bf92f3577b34da6a3ce929d0e0e4736-");
    }

    @Test
    @DisplayName("Module 12.5: Context lifecycle guarantees complete ThreadLocal cleanup")
    void testContextLifecycleGuaranteesThreadCleanup() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/companies");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        correlationFilter.doFilter(request, response, chain);

        // After filter completion, ThreadLocal and MDC must be completely clear
        assertThat(MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID)).isNull();
        assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isNull();
        assertThat(MDC.get(CorrelationContext.MDC_KEY_TRACE_ID)).isNull();
        assertThat(MDC.get(CorrelationContext.MDC_KEY_SPAN_ID)).isNull();
        assertThat(MDC.get("clientIp")).isNull();
        assertThat(CorrelationContext.getCorrelationId()).isEmpty();
    }

    @Test
    @DisplayName("Module 12.6: MdcTaskDecorator propagates MDC context to asynchronous worker threads")
    void testMdcTaskDecoratorPropagatesToAsyncThreads() throws Exception {
        CorrelationContext.setContext("req-async-001", "corr-async-001", "trace-async-001", "span-async-001");

        MdcTaskDecorator decorator = new MdcTaskDecorator();
        AtomicReference<String> childRequestId = new AtomicReference<>();
        AtomicReference<String> childCorrelationId = new AtomicReference<>();

        Runnable task = decorator.decorate(() -> {
            childRequestId.set(MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID));
            childCorrelationId.set(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID));
        });

        CompletableFuture.runAsync(task).get();

        assertThat(childRequestId.get()).isEqualTo("req-async-001");
        assertThat(childCorrelationId.get()).isEqualTo("corr-async-001");
    }

    @Test
    @DisplayName("Module 12.7: SensitiveDataRedactor masks passwords, tokens, OTPs, and emails")
    void testSensitiveDataRedactorMasksCredentials() {
        String sensitiveJson = "{\"email\":\"alice.recruiter@alpha.com\",\"password\":\"SecretPassword123!\",\"refreshToken\":\"rt_secret_token_abc\",\"otp\":\"123456\"}";
        String redacted = SensitiveDataRedactor.redact(sensitiveJson);

        assertThat(redacted).doesNotContain("SecretPassword123!");
        assertThat(redacted).doesNotContain("rt_secret_token_abc");
        assertThat(redacted).doesNotContain("123456");
        assertThat(redacted).contains("[REDACTED]");

        String maskedEmail = SensitiveDataRedactor.maskEmail("alice.recruiter@alpha.com");
        assertThat(maskedEmail).isEqualTo("a***@alpha.com");
    }

    @Test
    @DisplayName("Module 12.8: HTTP Request metrics record execution with low-cardinality route templates")
    void testHttpRequestMetricsLowCardinalityNormalization() {
        // Test route normalization
        String normalized1 = UriTemplateNormalizer.normalizeUri("/api/companies/123/members/456");
        assertThat(normalized1).isEqualTo("/api/companies/{id}/members/{id}");

        String normalized2 = UriTemplateNormalizer.normalizeUri("/api/applications/550e8400-e29b-41d4-a716-446655440000");
        assertThat(normalized2).isEqualTo("/api/applications/{uuid}");

        // Record metrics
        httpRequestObservabilityMetrics.recordHttpRequest("GET", "/api/jobs/888", 200, Duration.ofMillis(55));

        MeterRegistry registry = httpRequestObservabilityMetrics.getMeterRegistry();
        Counter counter = registry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_REQUESTS_TOTAL)
                .tag("uri", "/api/jobs/{id}")
                .tag("method", "GET")
                .tag("status_class", "2xx")
                .tag("outcome", "SUCCESS")
                .counter();

        assertThat(counter).isNotNull();
        assertThat(counter.count()).isGreaterThanOrEqualTo(1.0);

        Timer timer = registry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_REQUEST_DURATION)
                .tag("uri", "/api/jobs/{id}")
                .tag("method", "GET")
                .timer();

        assertThat(timer).isNotNull();
        assertThat(timer.count()).isGreaterThanOrEqualTo(1L);
    }

    @Test
    @DisplayName("Module 12.9: ErrorResponse envelope captures correlationId and requestId from context")
    void testErrorResponseEnvelopeCapturesCorrelationAndRequestId() {
        CorrelationContext.setCorrelationId("corr-err-999");
        MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, "req-err-888");

        ErrorResponse response = ErrorResponse.of(
                500,
                "Internal Server Error",
                "An unexpected internal error occurred. Please try again later.",
                "/api/v1/jobs/test"
        );

        assertThat(response.getCorrelationId()).isEqualTo("corr-err-999");
        assertThat(response.getRequestId()).isEqualTo("req-err-888");
        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getError()).isEqualTo("Internal Server Error");
    }

    @Test
    @DisplayName("Module 12.10: Observability health contributor reports operational subsystem status")
    void testObservabilityHealthIndicatorReportsOperationalStatus() {
        Health health = observabilityHealthIndicator.health();

        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails()).containsEntry("requestCorrelation", "ENABLED");
        assertThat(health.getDetails()).containsEntry("w3cTracing", "READY");
        assertThat(health.getDetails()).containsEntry("metricsCollection", "ACTIVE");
        assertThat(health.getDetails()).containsEntry("databaseConnectivity", "UP");
        assertThat(health.getDetails()).doesNotContainKey("password");
        assertThat(health.getDetails()).doesNotContainKey("secret");
    }
}
