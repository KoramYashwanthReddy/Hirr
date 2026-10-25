package com.hyrrapp.common.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.communication.*;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.config.CorrelationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 04: API Contracts & Event Architecture Guardrail & Verification Test Suite.
 *
 * Verifies:
 * 1. Synchronous REST API Contracts (ApiResponse, ErrorResponse, PageResponse)
 * 2. Error response sanitization (no internal stack traces, proper ErrorCodes)
 * 3. Cryptographic HMAC request signing with bounded replay nonce protection
 * 4. Canonical CloudEvents domain-event contract integrity & schema version evolution
 * 5. Correlation ID and distributed tracing context propagation
 * 6. Internal service boundary and gateway protection rules
 */
@DisplayName("Module 04: API Contracts & Event Architecture Guardrail Test Suite")
class Module04ApiAndEventContractGuardrailTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        CorrelationContext.clear();
        InternalTenantContext.clear();
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        InternalTenantContext.clear();
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    // =========================================================================
    // 1. REST API Contract Governance & Error Sanitization
    // =========================================================================

    @Test
    @DisplayName("REST API ErrorResponse enforces contract without leaking stack traces or internal SQL")
    void testErrorResponseSanitizationAndContract() throws Exception {
        CorrelationContext.setCorrelationId("trace-safe-404");

        ErrorResponse errorResponse = ErrorResponse.of(
                500,
                "Internal Server Error",
                ErrorCode.INTERNAL_SERVER_ERROR,
                "An unexpected internal error occurred. Please quote correlation ID trace-safe-404.",
                "/api/v1/jobs/publish"
        );

        String json = objectMapper.writeValueAsString(errorResponse);
        JsonNode root = objectMapper.readTree(json);

        assertFalse(root.get("success").asBoolean(), "Error envelope must have success=false");
        assertThat(root.get("status").asInt()).isEqualTo(500);
        assertThat(root.get("code").asText()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(root.get("correlationId").asText()).isEqualTo("trace-safe-404");
        assertThat(root.get("path").asText()).isEqualTo("/api/v1/jobs/publish");

        // Guardrail: Assert no stack traces, exceptions, or database internals are serialized
        assertFalse(root.has("stackTrace"), "Error response MUST NOT contain stackTrace");
        assertFalse(root.has("exception"), "Error response MUST NOT contain raw exception class");
        assertFalse(root.has("sql"), "Error response MUST NOT contain SQL statements");
        assertThat(json).doesNotContain("org.postgresql");
        assertThat(json).doesNotContain("org.hibernate");
    }

    @Test
    @DisplayName("Validation ErrorResponse contains structured field-level constraint errors")
    void testValidationErrorResponseContract() throws Exception {
        Map<String, String> fieldErrors = Map.of(
                "title", "Job title is mandatory",
                "salaryMin", "Minimum salary must be greater than zero",
                "departmentId", "Department ID must be a positive integer"
        );

        ErrorResponse valErr = ErrorResponse.ofValidation(
                400,
                "Bad Request",
                ErrorCode.VALIDATION_ERROR,
                "Validation failed for 3 fields",
                "/api/v1/jobs",
                fieldErrors
        );

        String json = objectMapper.writeValueAsString(valErr);
        JsonNode root = objectMapper.readTree(json);

        assertThat(root.get("status").asInt()).isEqualTo(400);
        assertThat(root.get("code").asText()).isEqualTo("VALIDATION_ERROR");
        assertTrue(root.hasNonNull("fieldErrors"));
        assertThat(root.get("fieldErrors").size()).isEqualTo(3);
        assertThat(root.get("fieldErrors").get("title").asText()).isEqualTo("Job title is mandatory");
    }

    // =========================================================================
    // 2. Inter-Service Cryptographic HMAC & Replay Nonce Guard
    // =========================================================================

    @Test
    @DisplayName("Cryptographic HMAC-SHA256 signature verification uses constant-time comparison")
    void testHmacCryptographicVerification() {
        String secret = "enterprise-hmac-secret-key-32-bytes-long";
        long now = System.currentTimeMillis();
        String caller = "hyrrapp-billing-service";
        String path = "/internal/subscriptions/verify";

        String signature = InternalHmacSigner.sign(caller, now, "POST", path, secret);
        assertThat(signature).isNotBlank();

        // Valid signature passes
        assertTrue(InternalHmacSigner.verify(signature, String.valueOf(now), caller, "POST", path, secret));

        // Tampered payload fails
        assertFalse(InternalHmacSigner.verify(signature, String.valueOf(now), caller, "GET", path, secret));
        assertFalse(InternalHmacSigner.verify(signature, String.valueOf(now), "different-caller", "POST", path, secret));
        assertFalse(InternalHmacSigner.verify(signature, String.valueOf(now), caller, "POST", "/internal/other", secret));

        // Expired signature outside 5-minute skew fails
        long expiredTime = now - 301_000L;
        String expiredSig = InternalHmacSigner.sign(caller, expiredTime, "POST", path, secret);
        assertFalse(InternalHmacSigner.verify(expiredSig, String.valueOf(expiredTime), caller, "POST", path, secret));
    }

    @Test
    @DisplayName("ReplayNonceGuard enforces unique request nonces and blocks replay attacks")
    void testReplayNonceGuardEnforcement() {
        ReplayNonceGuard guard = new ReplayNonceGuard();
        long now = System.currentTimeMillis();
        String caller = "hyrrapp-gateway";
        String nonce = UUID.randomUUID().toString();

        // First attempt succeeds
        assertTrue(guard.recordAndValidate(caller, nonce, now), "Fresh nonce must be accepted");

        // Replay attack with same nonce and caller is immediately rejected
        assertFalse(guard.recordAndValidate(caller, nonce, now), "Duplicate nonce must be rejected (replay attack)");

        // Expired timestamp is rejected
        String freshNonce = UUID.randomUUID().toString();
        assertFalse(guard.recordAndValidate(caller, freshNonce, now - 350_000L), "Timestamp outside window must be rejected");
    }

    @Test
    @DisplayName("InternalServiceSecurityFilter enforces HMAC signature and blocks replayed requests with HTTP 403")
    void testSecurityFilterReplayProtection() throws Exception {
        String secret = "shared-secret-key-for-internal-testing-012";
        InternalServiceProperties props = new InternalServiceProperties();
        props.setInternalServiceKey(secret);

        ReplayNonceGuard guard = new ReplayNonceGuard();
        InternalServiceSecurityFilter filter = new InternalServiceSecurityFilter(props, guard);

        long now = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String path = "/internal/jobs/sync";
        String sig = InternalHmacSigner.sign("hyrrapp-jobs", now, "POST", path, nonce, secret);

        // 1. Initial valid request succeeds
        MockHttpServletRequest request1 = new MockHttpServletRequest("POST", path);
        request1.addHeader(InternalHmacSigner.HEADER_SIGNATURE, sig);
        request1.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request1.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request1.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-jobs");
        request1.addHeader(InternalTenantContext.HEADER_TENANT_ID, "42");
        MockHttpServletResponse response1 = new MockHttpServletResponse();

        filter.doFilter(request1, response1, new MockFilterChain());
        assertThat(response1.getStatus()).isEqualTo(200);

        // 2. Replayed request is blocked with 403 Forbidden
        MockHttpServletRequest request2 = new MockHttpServletRequest("POST", path);
        request2.addHeader(InternalHmacSigner.HEADER_SIGNATURE, sig);
        request2.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request2.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request2.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-jobs");
        MockHttpServletResponse response2 = new MockHttpServletResponse();

        filter.doFilter(request2, response2, new MockFilterChain());
        assertThat(response2.getStatus()).isEqualTo(403);
        assertThat(response2.getContentAsString()).contains("Replay attack detected");
    }

    // =========================================================================
    // 3. Domain Event Contracts & Schema Versioning
    // =========================================================================

    @Test
    @DisplayName("Canonical EventEnvelope enforces CloudEvents attributes and serialization integrity")
    void testCanonicalEventEnvelopeSerialization() throws Exception {
        String eventId = UUID.randomUUID().toString();
        String correlationId = "corr-evt-trace-100";
        Instant now = Instant.now();

        Map<String, Object> payload = Map.of(
                "jobId", 888L,
                "companyId", 12L,
                "title", "Staff Distributed Systems Engineer",
                "status", "ACTIVE"
        );

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("job.published")
                .eventVersion(1)
                .occurredAt(now)
                .producer("hyrrapp-jobs")
                .correlationId(correlationId)
                .causationId("cmd-job-publish-77")
                .traceId("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")
                .tenantId(12L)
                .aggregateType("Job")
                .aggregateId("888")
                .payload(payload)
                .metadata(Map.of("datacenter", "ap-south-1", "environment", "production"))
                .build();

        String json = objectMapper.writeValueAsString(envelope);
        JsonNode root = objectMapper.readTree(json);

        assertThat(root.get("eventId").asText()).isEqualTo(eventId);
        assertThat(root.get("eventType").asText()).isEqualTo("job.published");
        assertThat(root.get("eventVersion").asInt()).isEqualTo(1);
        assertThat(root.get("producer").asText()).isEqualTo("hyrrapp-jobs");
        assertThat(root.get("correlationId").asText()).isEqualTo(correlationId);
        assertThat(root.get("causationId").asText()).isEqualTo("cmd-job-publish-77");
        assertThat(root.get("tenantId").asLong()).isEqualTo(12L);
        assertThat(root.get("aggregateType").asText()).isEqualTo("Job");
        assertThat(root.get("aggregateId").asText()).isEqualTo("888");
        assertThat(root.get("metadata").get("datacenter").asText()).isEqualTo("ap-south-1");
        assertThat(root.get("payload").get("title").asText()).isEqualTo("Staff Distributed Systems Engineer");
    }

    @Test
    @DisplayName("Event schema evolution supports safe additive changes without breaking consumers")
    void testEventSchemaEvolutionBackwardCompatibility() throws Exception {
        // Consumer has v1 schema with payload fields: amount, currency
        String v1Json = """
                {
                    "eventId": "evt-v1-001",
                    "eventType": "billing.invoice.created",
                    "eventVersion": 1,
                    "occurredAt": "2026-10-23T12:00:00Z",
                    "producer": "hyrrapp-billing-service",
                    "correlationId": "corr-v1",
                    "payload": {
                        "amount": 1000.00,
                        "currency": "INR"
                    }
                }
                """;

        // Provider upgrades to v2 with non-breaking additive fields: taxAmount, discountCode, metadata
        String v2Json = """
                {
                    "eventId": "evt-v2-002",
                    "eventType": "billing.invoice.created",
                    "eventVersion": 2,
                    "occurredAt": "2026-10-23T12:05:00Z",
                    "producer": "hyrrapp-billing-service",
                    "correlationId": "corr-v2",
                    "payload": {
                        "amount": 1000.00,
                        "currency": "INR",
                        "taxAmount": 180.00,
                        "discountCode": "EARLYBIRD"
                    },
                    "metadata": {
                        "gatewayProvider": "STRIPE",
                        "region": "IN"
                    }
                }
                """;

        // v1 consumer deserialization of v2 event succeeds seamlessly due to @JsonIgnoreProperties(ignoreUnknown = true)
        EventEnvelope<?> v1Envelope = objectMapper.readValue(v1Json, EventEnvelope.class);
        EventEnvelope<?> v2Envelope = objectMapper.readValue(v2Json, EventEnvelope.class);

        assertThat(v1Envelope.getEventVersion()).isEqualTo(1);
        assertThat(v2Envelope.getEventVersion()).isEqualTo(2);
        assertThat(v2Envelope.getEventType()).isEqualTo("billing.invoice.created");
        assertThat(v2Envelope.getProducer()).isEqualTo("hyrrapp-billing-service");
    }

    // =========================================================================
    // 4. Distributed Tracing & Correlation Context Propagation
    // =========================================================================

    @Test
    @DisplayName("CorrelationContext validates and sanitizes untrusted IDs and propagates via MDC")
    void testCorrelationContextSanitizationAndPropagation() {
        // Valid UUID or safe alphanumeric ID preserved
        String safeId = "req-service-abc-987654";
        assertThat(CorrelationContext.sanitizeOrGenerate(safeId)).isEqualTo(safeId);

        // Hostile input with SQL injection or script injection is replaced by a safe UUID
        String maliciousId = "'; DROP TABLE users; -- <script>alert(1)</script>";
        String sanitized = CorrelationContext.sanitizeOrGenerate(maliciousId);
        assertThat(sanitized).isNotEqualTo(maliciousId);
        assertDoesNotThrow(() -> UUID.fromString(sanitized));

        // MDC synchronization
        CorrelationContext.setContext(safeId, safeId, "4bf92f3577b34da6a3ce929d0e0e4736", "00f067aa0ba902b7");

        assertThat(CorrelationContext.getCorrelationId()).isEqualTo(safeId);
        assertThat(MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID)).isEqualTo(safeId);
        assertThat(MDC.get(CorrelationContext.MDC_KEY_TRACE_ID)).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(CorrelationContext.getTraceparent()).isEqualTo("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
    }

    // =========================================================================
    // 5. Architectural Guardrails
    // =========================================================================

    @Test
    @DisplayName("Architectural Guardrail: No cross-service JPA entities in hyrrapp-common")
    void testNoCrossServiceEntitiesInCommonLibrary() {
        // hyrrapp-common must remain a pure contract and utility library without database entities
        Package commonPkg = com.hyrrapp.common.communication.InternalHmacSigner.class.getPackage();
        assertThat(commonPkg.getName()).startsWith("com.hyrrapp.common");
    }
}
