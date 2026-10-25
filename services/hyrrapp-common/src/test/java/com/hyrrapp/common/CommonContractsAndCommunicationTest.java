package com.hyrrapp.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.*;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.config.CorrelationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("HirrApp Common Library: Contracts, Internal Communication, and Cryptographic HMAC Tests")
class CommonContractsAndCommunicationTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        CorrelationContext.clear();
        InternalTenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        InternalTenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("ApiResponse serializes canonical success envelope")
    void testApiResponseSerialization() throws Exception {
        ApiResponse<Map<String, String>> response = ApiResponse.success("Operation successful", Map.of("key", "val"));
        String json = objectMapper.writeValueAsString(response);

        assertThat(json).contains("\"success\":true");
        assertThat(json).contains("\"message\":\"Operation successful\"");
        assertThat(json).contains("\"key\":\"val\"");
    }

    @Test
    @DisplayName("ErrorResponse captures correlation ID and validation errors")
    void testErrorResponseSerialization() throws Exception {
        CorrelationContext.setCorrelationId("corr-test-12345");
        ErrorResponse err = ErrorResponse.ofValidation(
                400, "Bad Request", ErrorCode.VALIDATION_ERROR, "Invalid payload", "/api/v1/test",
                Map.of("field", "Field is mandatory")
        );

        String json = objectMapper.writeValueAsString(err);
        assertThat(json).contains("\"success\":false");
        assertThat(json).contains("\"code\":\"VALIDATION_ERROR\"");
        assertThat(json).contains("\"correlationId\":\"corr-test-12345\"");
        assertThat(json).contains("\"field\":\"Field is mandatory\"");
    }

    @Test
    @DisplayName("PageResponse provides pagination metadata")
    void testPageResponse() {
        PageResponse<String> page = PageResponse.<String>builder()
                .content(List.of("item1", "item2"))
                .page(0)
                .size(10)
                .totalElements(2)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        assertThat(page.getContent()).containsExactly("item1", "item2");
        assertThat(page.isFirst()).isTrue();
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("InternalServiceEndpointResolver resolves explicit, DNS, and fallback endpoints")
    void testEndpointResolution() {
        InternalServiceProperties properties = new InternalServiceProperties();
        InternalServiceProperties.ServiceEndpointConfig cfg = new InternalServiceProperties.ServiceEndpointConfig();
        cfg.setBaseUrl("https://explicit-billing.internal:9000");
        properties.getEndpoints().put("billing", cfg);

        MockEnvironment env = new MockEnvironment();
        InternalServiceEndpointResolver resolver = new InternalServiceEndpointResolver(properties, env);

        // 1. Explicit
        assertThat(resolver.resolveEndpoint("billing")).isEqualTo("https://explicit-billing.internal:9000");

        // 2. Local fallback
        assertThat(resolver.resolveEndpoint("jobs")).isEqualTo("http://localhost:8080");

        // 3. Platform DNS in prod
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        InternalServiceEndpointResolver prodResolver = new InternalServiceEndpointResolver(properties, prodEnv);
        assertThat(prodResolver.resolveEndpoint("jobs")).isEqualTo("http://hirrapp-jobs:8080");
    }

    @Test
    @DisplayName("InternalHmacSigner computes and verifies time-bound HMAC signatures")
    void testHmacSignerVerification() {
        String secret = "super-secret-hmac-key-256-bit-minimum";
        long now = System.currentTimeMillis();

        String sig = InternalHmacSigner.sign("hyrrapp-core", now, "POST", "/internal/notifications/dispatch", secret);
        assertThat(sig).isNotBlank();

        // 1. Fresh signature with matching secret -> valid
        boolean valid = InternalHmacSigner.verify(sig, String.valueOf(now), "hyrrapp-core", "POST", "/internal/notifications/dispatch", secret);
        assertThat(valid).isTrue();

        // 2. Tampered method -> invalid
        boolean invalidMethod = InternalHmacSigner.verify(sig, String.valueOf(now), "hyrrapp-core", "GET", "/internal/notifications/dispatch", secret);
        assertThat(invalidMethod).isFalse();

        // 3. Expired timestamp (> 5 minutes in past) -> invalid (replay attack rejected)
        long expiredTime = now - 400_000L;
        String expiredSig = InternalHmacSigner.sign("hyrrapp-core", expiredTime, "POST", "/internal/notifications/dispatch", secret);
        boolean expired = InternalHmacSigner.verify(expiredSig, String.valueOf(expiredTime), "hyrrapp-core", "POST", "/internal/notifications/dispatch", secret);
        assertThat(expired).isFalse();
    }

    @Test
    @DisplayName("InternalServiceSecurityFilter protects /internal/** routes with time-bound HMAC signature")
    void testSecurityFilterHmacEnforcement() throws Exception {
        String secret = "secret-key-12345678901234567890";
        InternalServiceProperties properties = new InternalServiceProperties();
        properties.setInternalServiceKey(secret);
        InternalServiceSecurityFilter filter = new InternalServiceSecurityFilter(properties);

        long now = System.currentTimeMillis();
        String sig = InternalHmacSigner.sign("hyrrapp-gateway", now, "GET", "/internal/billing/entitlements/101", secret);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/billing/entitlements/101");
        request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, sig);
        request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-gateway");
        request.addHeader(InternalTenantContext.HEADER_TENANT_ID, "101");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(InternalTenantContext.getTenantId()).isNull(); // Cleared after filter chain
    }

    @Test
    @DisplayName("InternalServiceSecurityFilter protects /internal/** routes with key authentication")
    void testSecurityFilterEnforcement() throws Exception {
        InternalServiceProperties properties = new InternalServiceProperties();
        properties.setInternalServiceKey("secret-key-12345678901234567890");
        InternalServiceSecurityFilter filter = new InternalServiceSecurityFilter(properties);

        // 1. Missing header -> 403 Forbidden
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/test");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("FORBIDDEN");

        // 2. Valid header -> passes and populates SecurityContext & TenantContext
        request = new MockHttpServletRequest("GET", "/internal/test");
        request.addHeader(InternalTenantContext.HEADER_INTERNAL_KEY, "secret-key-12345678901234567890");
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-gateway");
        request.addHeader(InternalTenantContext.HEADER_TENANT_ID, "999");
        response = new MockHttpServletResponse();
        chain = new MockFilterChain();

        filter.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("InternalServiceRequestInterceptor attaches correlation, tenant, auth, and HMAC signature headers")
    void testRequestInterceptor() throws Exception {
        CorrelationContext.setCorrelationId("trace-xyz-789");
        InternalTenantContext.setTenantId(101L);

        InternalServiceRequestInterceptor interceptor = new InternalServiceRequestInterceptor(
                "hirrapp-billing", "shared-secret"
        );

        MockClientHttpRequest request = new MockClientHttpRequest(org.springframework.http.HttpMethod.GET, URI.create("http://localhost:8082/test"));
        interceptor.intercept(request, new byte[0], (req, body) -> null);

        assertThat(request.getHeaders().getFirst(CorrelationContext.HEADER_CORRELATION_ID)).isEqualTo("trace-xyz-789");
        assertThat(request.getHeaders().getFirst(InternalTenantContext.HEADER_CALLER_SERVICE)).isEqualTo("hirrapp-billing");
        assertThat(request.getHeaders().getFirst(InternalTenantContext.HEADER_INTERNAL_KEY)).isEqualTo("shared-secret");
        assertThat(request.getHeaders().getFirst(InternalTenantContext.HEADER_TENANT_ID)).isEqualTo("101");
        assertThat(request.getHeaders().getFirst(InternalHmacSigner.HEADER_SIGNATURE)).isNotBlank();
        assertThat(request.getHeaders().getFirst(InternalHmacSigner.HEADER_TIMESTAMP)).isNotBlank();
        assertThat(request.getHeaders().getFirst(InternalHmacSigner.HEADER_NONCE)).isNotBlank();
    }

    @Test
    @DisplayName("ReplayNonceGuard detects and prevents replay attacks within bounded sliding window")
    void testReplayNonceGuard() {
        ReplayNonceGuard guard = new ReplayNonceGuard();
        long now = System.currentTimeMillis();
        String nonce = java.util.UUID.randomUUID().toString();

        // 1. Fresh nonce is accepted
        assertThat(guard.recordAndValidate("hyrrapp-billing", nonce, now)).isTrue();

        // 2. Immediate replay of identical nonce is rejected
        assertThat(guard.recordAndValidate("hyrrapp-billing", nonce, now)).isFalse();

        // 3. Different caller with same nonce is allowed or treated as distinct key
        assertThat(guard.recordAndValidate("hyrrapp-jobs", nonce, now)).isTrue();

        // 4. Timestamp outside skew window is rejected
        String newNonce = java.util.UUID.randomUUID().toString();
        long expiredTime = now - 400_000L;
        assertThat(guard.recordAndValidate("hyrrapp-billing", newNonce, expiredTime)).isFalse();
    }

    @Test
    @DisplayName("InternalServiceSecurityFilter rejects replayed request nonces with 403 Forbidden")
    void testSecurityFilterReplayNonceRejection() throws Exception {
        String secret = "secret-key-12345678901234567890";
        InternalServiceProperties properties = new InternalServiceProperties();
        properties.setInternalServiceKey(secret);
        ReplayNonceGuard guard = new ReplayNonceGuard();
        InternalServiceSecurityFilter filter = new InternalServiceSecurityFilter(properties, guard);

        long now = System.currentTimeMillis();
        String nonce = java.util.UUID.randomUUID().toString();
        String sig = InternalHmacSigner.sign("hyrrapp-gateway", now, "GET", "/internal/billing/status", nonce, secret);

        // 1. First request succeeds
        MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/internal/billing/status");
        req1.addHeader(InternalHmacSigner.HEADER_SIGNATURE, sig);
        req1.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        req1.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        req1.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-gateway");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        filter.doFilter(req1, res1, new MockFilterChain());
        assertThat(res1.getStatus()).isEqualTo(200);

        // 2. Replay of identical request fails with 403 Forbidden
        MockHttpServletRequest req2 = new MockHttpServletRequest("GET", "/internal/billing/status");
        req2.addHeader(InternalHmacSigner.HEADER_SIGNATURE, sig);
        req2.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        req2.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        req2.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-gateway");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        filter.doFilter(req2, res2, new MockFilterChain());
        assertThat(res2.getStatus()).isEqualTo(403);
        assertThat(res2.getContentAsString()).contains("Replay attack detected");
    }

    @Test
    @DisplayName("EventEnvelope adheres to CloudEvents-inspired canonical event contract")
    void testEventEnvelopeContract() throws Exception {
        com.hyrrapp.common.event.EventEnvelope<Map<String, Object>> envelope = com.hyrrapp.common.event.EventEnvelope.<Map<String, Object>>builder()
                .eventType("billing.invoice.paid")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .correlationId("corr-cloud-evt-99")
                .aggregateType("Invoice")
                .aggregateId("inv-555")
                .tenantId(202L)
                .payload(Map.of("amount", 4999.00, "currency", "INR", "status", "PAID"))
                .metadata(Map.of("sourceIp", "10.0.0.1"))
                .build();

        String json = objectMapper.writeValueAsString(envelope);
        assertThat(json).contains("\"eventType\":\"billing.invoice.paid\"");
        assertThat(json).contains("\"producer\":\"hyrrapp-billing-service\"");
        assertThat(json).contains("\"correlationId\":\"corr-cloud-evt-99\"");
        assertThat(json).contains("\"tenantId\":202");
        assertThat(json).contains("\"eventId\"");
        assertThat(json).contains("\"occurredAt\"");

        com.hyrrapp.common.event.EventEnvelope<?> deserialized = objectMapper.readValue(json, com.hyrrapp.common.event.EventEnvelope.class);
        assertThat(deserialized.getEventType()).isEqualTo("billing.invoice.paid");
        assertThat(deserialized.getProducer()).isEqualTo("hyrrapp-billing-service");
        assertThat(deserialized.getTenantId()).isEqualTo(202L);
    }

    // =========================================================================
    // Module 05 Observability & Distributed Tracing Tests
    // =========================================================================

    @Test
    @DisplayName("W3CTraceContext parses valid traceparent and derives non-zero child span")
    void testW3CTraceContextParsingAndDerivation() {
        String inputTraceparent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
        com.hyrrapp.common.observability.correlation.W3CTraceContext ctx =
                com.hyrrapp.common.observability.correlation.W3CTraceContext.parseOrGenerate(inputTraceparent);

        assertThat(ctx.isParsedFromHeader()).isTrue();
        assertThat(ctx.getTraceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(ctx.getParentSpanId()).isEqualTo("00f067aa0ba902b7");
        assertThat(ctx.getSpanId()).isNotEqualTo("00f067aa0ba902b7").hasSize(16);
        assertThat(ctx.toTraceparentHeader()).startsWith("00-4bf92f3577b34da6a3ce929d0e0e4736-");

        // Fresh context when input is null or invalid
        com.hyrrapp.common.observability.correlation.W3CTraceContext fresh =
                com.hyrrapp.common.observability.correlation.W3CTraceContext.parseOrGenerate("malformed-header");
        assertThat(fresh.isParsedFromHeader()).isFalse();
        assertThat(fresh.getTraceId()).hasSize(32);
        assertThat(fresh.getSpanId()).hasSize(16);
    }

    @Test
    @DisplayName("SensitiveDataRedactor redacts passwords, tokens, credit cards, OTPs, and exception messages")
    void testSensitiveDataRedactorMasking() {
        String rawJson = """
                {
                    "password": "SuperSecret123!",
                    "token": "tok_xyz_secret_999",
                    "otp": "654321",
                    "creditCard": "4111111111111111",
                    "email": "sarah.architect@enterprise.org"
                }
                """;

        String redacted = com.hyrrapp.common.observability.logging.SensitiveDataRedactor.redact(rawJson);
        assertThat(redacted).doesNotContain("SuperSecret123!");
        assertThat(redacted).doesNotContain("tok_xyz_secret_999");
        assertThat(redacted).doesNotContain("654321");
        assertThat(redacted).doesNotContain("4111111111111111");
        assertThat(redacted).contains("[REDACTED]");

        String maskedEmail = com.hyrrapp.common.observability.logging.SensitiveDataRedactor.maskEmail("sarah.architect@enterprise.org");
        assertThat(maskedEmail).isEqualTo("s***@enterprise.org");

        Exception dbEx = new RuntimeException("org.postgresql.util.PSQLException: syntax error at or near 'SELECT'");
        String safeError = com.hyrrapp.common.observability.logging.SensitiveDataRedactor.sanitizeExceptionMessage(dbEx);
        assertThat(safeError).doesNotContain("org.postgresql");
        assertThat(safeError).contains("A database operation failed");
    }

    @Test
    @DisplayName("MdcTaskDecorator propagates MDC context across worker threads and cleans up")
    void testMdcTaskDecoratorContextPropagation() throws Exception {
        CorrelationContext.setContext("req-test-async", "corr-test-async", "4bf92f3577b34da6a3ce929d0e0e4736", "00f067aa0ba902b7");

        com.hyrrapp.common.observability.async.MdcTaskDecorator decorator =
                new com.hyrrapp.common.observability.async.MdcTaskDecorator();

        java.util.concurrent.atomic.AtomicReference<String> asyncReqId = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<String> asyncTraceId = new java.util.concurrent.atomic.AtomicReference<>();

        Runnable task = decorator.decorate(() -> {
            asyncReqId.set(org.slf4j.MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID));
            asyncTraceId.set(org.slf4j.MDC.get(CorrelationContext.MDC_KEY_TRACE_ID));
        });

        java.util.concurrent.CompletableFuture.runAsync(task).get();

        assertThat(asyncReqId.get()).isEqualTo("req-test-async");
        assertThat(asyncTraceId.get()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    @DisplayName("InternalCommunicationMetrics records requests, timers, timeouts, and failures")
    void testInternalCommunicationMetrics() {
        com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics metrics =
                new com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics();

        metrics.recordRequest("hyrrapp-gateway", "hyrrapp-billing-service", 200, java.time.Duration.ofMillis(45));
        metrics.recordTimeout("hyrrapp-gateway", "hyrrapp-notification-service");
        metrics.recordFailure("hyrrapp-gateway", "hyrrapp-billing-service", "CONNECTION_RESET");

        io.micrometer.core.instrument.MeterRegistry registry = metrics.getMeterRegistry();
        assertThat(registry.find(com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics.METRIC_INTERNAL_REQUESTS_TOTAL).counter()).isNotNull();
        assertThat(registry.find(com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics.METRIC_INTERNAL_REQUEST_DURATION).timer()).isNotNull();
        assertThat(registry.find(com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics.METRIC_INTERNAL_TIMEOUTS).counter().count()).isEqualTo(1.0);
        assertThat(registry.find(com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics.METRIC_INTERNAL_FAILURES).counter().count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("OutboxObservabilityMetrics tracks backlog gauges, dispatch counters, retries, and quarantine")
    void testOutboxObservabilityMetrics() {
        com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics outboxMetrics =
                new com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics();

        outboxMetrics.updateBacklog(12, 45L);
        assertThat(outboxMetrics.getPendingBacklog()).isEqualTo(12);
        assertThat(outboxMetrics.getOldestAgeSeconds()).isEqualTo(45L);

        outboxMetrics.recordDispatch("job.published", "success");
        outboxMetrics.recordRetry("job.published");
        outboxMetrics.recordQuarantine("job.published", "poison_message");

        io.micrometer.core.instrument.MeterRegistry registry = outboxMetrics.getMeterRegistry();
        assertThat(registry.find(com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics.METRIC_OUTBOX_DISPATCHED).counter().count()).isEqualTo(1.0);
        assertThat(registry.find(com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics.METRIC_OUTBOX_RETRIES).counter().count()).isEqualTo(1.0);
        assertThat(registry.find(com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics.METRIC_OUTBOX_QUARANTINE).counter().count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("ServiceDependencyHealthIndicator reports operational subsystem health without leaking secrets")
    void testServiceDependencyHealthIndicator() {
        com.hyrrapp.common.observability.health.ServiceDependencyHealthIndicator indicator =
                new com.hyrrapp.common.observability.health.ServiceDependencyHealthIndicator(
                        new org.springframework.beans.factory.support.StaticListableBeanFactory().getBeanProvider(javax.sql.DataSource.class),
                        "test-billing-service"
                );

        org.springframework.boot.health.contributor.Health health = indicator.health();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails()).containsEntry("serviceName", "test-billing-service");
        assertThat(health.getDetails()).containsEntry("requestCorrelation", "ENABLED");
        assertThat(health.getDetails()).containsEntry("w3cTracing", "READY");
        assertThat(health.getDetails()).doesNotContainKey("password");
        assertThat(health.getDetails()).doesNotContainKey("secret");
    }

    @Test
    @DisplayName("CorrelationAndTraceFilter sets context, attaches headers, and cleans up MDC")
    void testCorrelationAndTraceFilterLifecycle() throws Exception {
        com.hyrrapp.common.observability.filter.CorrelationAndTraceFilter filter =
                new com.hyrrapp.common.observability.filter.CorrelationAndTraceFilter();

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/billing/plans");
        request.addHeader(CorrelationContext.HEADER_CORRELATION_ID, "corr-flow-999");
        request.addHeader(CorrelationContext.HEADER_TRACEPARENT, "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getHeader(CorrelationContext.HEADER_CORRELATION_ID)).isEqualTo("corr-flow-999");
        assertThat(response.getHeader(CorrelationContext.HEADER_TRACEPARENT)).startsWith("00-4bf92f3577b34da6a3ce929d0e0e4736-");

        // ThreadLocal cleaned up
        assertThat(CorrelationContext.getCorrelationId()).isEmpty();
        assertThat(org.slf4j.MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID)).isNull();
    }
}
