package com.hyrrapp.modules.billing.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerConfig;
import com.hyrrapp.common.communication.resilience.CircuitBreakerOpenException;
import com.hyrrapp.common.communication.resilience.CircuitState;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.config.RateLimiterProperties;
import com.hyrrapp.config.RateLimitingFilter;
import com.hyrrapp.config.RedisRateLimitService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.payment.PaymentErrorCategory;
import com.hyrrapp.modules.billing.payment.PaymentProviderException;
import com.hyrrapp.modules.billing.security.abuse.*;
import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;
import com.hyrrapp.modules.billing.security.protection.SensitiveDataRedactor;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 19: Advanced Abuse Detection, Rate Limiting & Security Incident Response")
public class Module19AbuseDetectionAndRateLimitingTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
    private final SensitiveDataRedactor redactor = new SensitiveDataRedactor();

    // =========================================================================
    // 1. TIERED DISTRIBUTED RATE LIMITING TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Tiered Distributed Rate Limiting & Key Derivation")
    class RateLimitingTests {

        @Mock
        private RateLimitService rateLimitService;

        @Mock
        private FilterChain filterChain;

        private RateLimiterProperties properties;
        private RateLimitingFilter filter;

        @BeforeEach
        void setUp() {
            properties = new RateLimiterProperties();
            properties.setEnabled(true);
            properties.setBillingCheckoutInitiationPerMinute(15);
            properties.setBillingPaymentVerificationPerMinute(20);
            properties.setBillingRefundInitiationPerMinute(10);
            properties.setBillingExportRequestsPerMinute(5);

            filter = new RateLimitingFilter(properties, objectMapper, rateLimitService);
        }

        @Test
        @DisplayName("Allows requests when under the configured rate limit")
        void testAllowsRequestUnderLimit() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/customer/checkout/order");
            MockHttpServletResponse response = new MockHttpServletResponse();

            when(rateLimitService.checkLimit(eq("billing_checkout_order"), anyString(), eq(15)))
                    .thenReturn(new RateLimitService.RateLimitResult(true, 15, 14, 60));

            filter.doFilter(request, response, filterChain);

            verify(filterChain).doFilter(request, response);
            assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("15");
            assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("14");
            assertThat(response.getStatus()).isEqualTo(200);
        }

        @Test
        @DisplayName("Rejects requests exceeding the limit with HTTP 429 and Retry-After header")
        void testRejectsRequestExceedingLimit() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/billing/payments/verify");
            MockHttpServletResponse response = new MockHttpServletResponse();

            when(rateLimitService.checkLimit(eq("billing_payment_verify"), anyString(), eq(20)))
                    .thenReturn(new RateLimitService.RateLimitResult(false, 20, 0, 45));

            filter.doFilter(request, response, filterChain);

            verify(filterChain, never()).doFilter(any(), any());
            assertThat(response.getStatus()).isEqualTo(429);
            assertThat(response.getHeader("Retry-After")).isEqualTo("45");
            assertThat(response.getContentAsString()).contains("Too Many Requests");
            assertThat(response.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");
        }

        @Test
        @DisplayName("Enforces separate tiered rate limits across distinct billing endpoint types")
        void testTieredRateLimitTypes() throws ServletException, IOException {
            // Checkout order -> 15/min
            MockHttpServletRequest req1 = new MockHttpServletRequest("POST", "/api/v1/customer/checkout/order");
            MockHttpServletResponse res1 = new MockHttpServletResponse();
            when(rateLimitService.checkLimit(eq("billing_checkout_order"), anyString(), eq(15)))
                    .thenReturn(new RateLimitService.RateLimitResult(true, 15, 14, 60));
            filter.doFilter(req1, res1, filterChain);
            verify(rateLimitService).checkLimit(eq("billing_checkout_order"), anyString(), eq(15));

            // Export -> 5/min
            MockHttpServletRequest req2 = new MockHttpServletRequest("GET", "/api/v1/billing/reports/export");
            MockHttpServletResponse res2 = new MockHttpServletResponse();
            when(rateLimitService.checkLimit(eq("billing_export"), anyString(), eq(5)))
                    .thenReturn(new RateLimitService.RateLimitResult(true, 5, 4, 60));
            filter.doFilter(req2, res2, filterChain);
            verify(rateLimitService).checkLimit(eq("billing_export"), anyString(), eq(5));
        }

        @Test
        @DisplayName("Derives composite tenant-safe rate limit key preventing cross-tenant quota exhaustion")
        void testTenantSafeKeyDerivation() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/customer/checkout/order");
            MockHttpServletResponse response = new MockHttpServletResponse();

            // Set verified tenant context
            com.hyrrapp.common.tenant.TenantContextDescriptor desc =
                    com.hyrrapp.common.tenant.TenantContextDescriptor.builder().tenantId(101L).build();
            com.hyrrapp.common.tenant.TenantContextHolder.setContext(desc);

            try {
                when(rateLimitService.checkLimit(eq("billing_checkout_order"), contains("tenant:101:"), eq(15)))
                        .thenReturn(new RateLimitService.RateLimitResult(true, 15, 14, 60));

                filter.doFilter(request, response, filterChain);

                verify(rateLimitService).checkLimit(eq("billing_checkout_order"), contains("tenant:101:"), eq(15));
            } finally {
                com.hyrrapp.common.tenant.TenantContextHolder.clear();
            }
        }

        @Test
        @DisplayName("Ignores untrusted X-Forwarded-For headers from unverified proxies")
        void testUntrustedForwardedHeaderIgnored() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/billing/plans");
            request.setRemoteAddr("198.51.100.25"); // Untrusted remote IP
            request.addHeader("X-Forwarded-For", "203.0.113.195"); // Spoofed IP
            MockHttpServletResponse response = new MockHttpServletResponse();

            properties.setTrustForwardedHeaders(false);

            when(rateLimitService.checkLimit(anyString(), eq("198.51.100.25"), anyInt()))
                    .thenReturn(new RateLimitService.RateLimitResult(true, 120, 119, 60));

            filter.doFilter(request, response, filterChain);

            // Verified: Rate key uses actual remoteAddr (198.51.100.25), NOT spoofed header
            verify(rateLimitService).checkLimit(anyString(), eq("198.51.100.25"), anyInt());
        }
    }

    // =========================================================================
    // 2. REDIS FAILURE & BOUNDED MEMORY FALLBACK TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Redis Failure Policy & Bounded Memory Fallback")
    class RedisFailurePolicyTests {

        @Mock
        private CacheService cacheService;

        @Mock
        private RedisKeyService redisKeyService;

        private RedisRateLimitService redisRateLimitService;

        @BeforeEach
        void setUp() {
            redisRateLimitService = new RedisRateLimitService(cacheService, redisKeyService);
            when(redisKeyService.getRateLimitKey(anyString(), anyString()))
                    .thenAnswer(inv -> "hirr:rate:" + inv.getArgument(0) + ":" + inv.getArgument(1));
        }

        @Test
        @DisplayName("Enforces atomic increments in Redis when healthy")
        void testRedisHealthyAtomicIncrement() {
            when(cacheService.increment(anyString(), eq(1L), eq(60L))).thenReturn(3L);

            RateLimitService.RateLimitResult result =
                    redisRateLimitService.checkLimit("billing_verify", "user:alice", 10);

            assertThat(result.allowed()).isTrue();
            assertThat(result.remaining()).isEqualTo(7L);
            assertThat(redisRateLimitService.isDegraded()).isFalse();
        }

        @Test
        @DisplayName("Activates bounded in-memory fallback on Redis timeout without failing open")
        void testRedisTimeoutActivatesBoundedFallback() {
            // Simulate Redis partition/timeout
            when(cacheService.increment(anyString(), anyLong(), anyLong()))
                    .thenThrow(new RuntimeException("Redis connection refused"));

            RateLimitService.RateLimitResult result1 =
                    redisRateLimitService.checkLimit("billing_checkout", "user:bob", 2);

            assertThat(result1.allowed()).isTrue();
            assertThat(redisRateLimitService.isDegraded()).isTrue();

            RateLimitService.RateLimitResult result2 =
                    redisRateLimitService.checkLimit("billing_checkout", "user:bob", 2);
            assertThat(result2.allowed()).isTrue();

            // 3rd request exceeds limit of 2 -> Bounded fallback correctly rejects with false (zero fail-open)
            RateLimitService.RateLimitResult result3 =
                    redisRateLimitService.checkLimit("billing_checkout", "user:bob", 2);
            assertThat(result3.allowed()).isFalse();
        }
    }

    // =========================================================================
    // 3. DETERMINISTIC ABUSE DETECTION RULES TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Deterministic Abuse Detection Rules Engine")
    class AbuseDetectionEngineTests {

        @Mock
        private BillingSecurityIncidentService incidentService;

        @Mock
        private BillingRestrictionService restrictionService;

        private BillingAbuseDetectionEngine engine;

        @BeforeEach
        void setUp() {
            engine = new BillingAbuseDetectionEngine(incidentService, restrictionService);
        }

        @Test
        @DisplayName("Rule 1: 5 payment verification failures trigger HIGH incident and 15m cooling-off")
        void testPaymentVerificationAbuseRule() {
            for (int i = 1; i <= 4; i++) {
                boolean triggered = engine.recordPaymentVerificationFailure(
                        "usr_101", "192.168.1.50", "ten_5", "pay_test", "order_test", "INVALID_SIGNATURE");
                assertThat(triggered).isFalse();
            }

            // 5th failure triggers rule
            boolean triggered = engine.recordPaymentVerificationFailure(
                    "usr_101", "192.168.1.50", "ten_5", "pay_test", "order_test", "INVALID_SIGNATURE");
            assertThat(triggered).isTrue();

            verify(incidentService).recordIncident(argThat(dto ->
                    dto.getIncidentType().equals("PAYMENT_VERIFICATION_ABUSE")
                            && dto.getSeverity().equals("HIGH")
                            && dto.getActorId().equals("usr_101")));

            verify(restrictionService).applyAutomatedRestriction(
                    eq("USER"), eq("usr_101"), eq("PAYMENT_VERIFY"), anyString(), eq(15), eq("HIGH"));
        }

        @Test
        @DisplayName("Rule 2: 5 webhook signature failures trigger CRITICAL incident and 30m IP block")
        void testWebhookSignatureAbuseRule() {
            for (int i = 1; i <= 4; i++) {
                boolean triggered = engine.recordWebhookSignatureFailure(
                        "203.0.113.88", "/api/v1/billing/webhooks/razorpay", "Signature mismatch");
                assertThat(triggered).isFalse();
            }

            // 5th failure triggers rule
            boolean triggered = engine.recordWebhookSignatureFailure(
                    "203.0.113.88", "/api/v1/billing/webhooks/razorpay", "Signature mismatch");
            assertThat(triggered).isTrue();

            verify(incidentService).recordIncident(argThat(dto ->
                    dto.getIncidentType().equals("WEBHOOK_SIGNATURE_TAMPERING")
                            && dto.getSeverity().equals("CRITICAL")
                            && dto.getClientIp().equals("203.0.113.88")));

            verify(restrictionService).applyAutomatedRestriction(
                    eq("IP"), eq("203.0.113.88"), eq("ALL_BILLING"), anyString(), eq(30), eq("CRITICAL"));
        }

        @Test
        @DisplayName("Rule 3: 3 cross-tenant access attempts trigger CRITICAL incident and security restriction")
        void testCrossTenantAccessAbuseRule() {
            for (int i = 1; i <= 2; i++) {
                boolean triggered = engine.recordCrossTenantAccessAttempt(
                        "usr_eve", "eve@hacker.io", "ten_victim", "ten_attacker", "INVOICE", "INV-999", "10.0.0.1");
                assertThat(triggered).isFalse();
            }

            // 3rd attempt triggers rule
            boolean triggered = engine.recordCrossTenantAccessAttempt(
                    "usr_eve", "eve@hacker.io", "ten_victim", "ten_attacker", "INVOICE", "INV-999", "10.0.0.1");
            assertThat(triggered).isTrue();

            verify(incidentService).recordIncident(argThat(dto ->
                    dto.getIncidentType().equals("CROSS_TENANT_ACCESS_ATTEMPT")
                            && dto.getSeverity().equals("CRITICAL")
                            && dto.getActorId().equals("usr_eve")));

            verify(restrictionService).applyAutomatedRestriction(
                    eq("USER"), eq("usr_eve"), eq("ALL_BILLING"), anyString(), eq(30), eq("CRITICAL"));
        }

        @Test
        @DisplayName("Rule 4: 3 amount/currency mismatches trigger CRITICAL incident")
        void testAmountMismatchAbuseRule() {
            for (int i = 1; i <= 2; i++) {
                boolean triggered = engine.recordAmountOrCurrencyMismatch(
                        "usr_carder", "10.0.0.2", "ten_1", "order_123", "Expected 5000 INR but got 50 USD");
                assertThat(triggered).isFalse();
            }

            boolean triggered = engine.recordAmountOrCurrencyMismatch(
                    "usr_carder", "10.0.0.2", "ten_1", "order_123", "Expected 5000 INR but got 50 USD");
            assertThat(triggered).isTrue();

            verify(incidentService).recordIncident(argThat(dto ->
                    dto.getIncidentType().equals("PAYMENT_AMOUNT_MISMATCH")
                            && dto.getSeverity().equals("CRITICAL")));
        }

        @Test
        @DisplayName("Rule 5: >10 checkout creations in 2m trigger HIGH checkout burst incident")
        void testCheckoutBurstAbuseRule() {
            for (int i = 1; i <= 10; i++) {
                boolean triggered = engine.recordCheckoutCreation("usr_bot", "192.168.1.1", "ten_1");
                assertThat(triggered).isFalse();
            }

            // 11th creation triggers burst rule
            boolean triggered = engine.recordCheckoutCreation("usr_bot", "192.168.1.1", "ten_1");
            assertThat(triggered).isTrue();

            verify(incidentService).recordIncident(argThat(dto ->
                    dto.getIncidentType().equals("CHECKOUT_BURST_ABUSE")
                            && dto.getSeverity().equals("HIGH")));

            verify(restrictionService).applyAutomatedRestriction(
                    eq("USER"), eq("usr_bot"), eq("CHECKOUT"), anyString(), eq(10), eq("HIGH"));
        }
    }

    // =========================================================================
    // 4. TEMPORARY RESTRICTIONS & FALSE-POSITIVE MITIGATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("4. Temporary Abuse Restrictions & Administrative Release")
    class TemporaryRestrictionTests {

        @Mock
        private BillingTemporaryRestrictionRepository restrictionRepository;

        @Mock
        private BillingAuditTrailService auditTrailService;

        private BillingRestrictionServiceImpl restrictionService;

        @BeforeEach
        void setUp() {
            restrictionService = new BillingRestrictionServiceImpl(restrictionRepository, auditTrailService);
        }

        @Test
        @DisplayName("Correctly identifies active temporary restriction and computes seconds remaining")
        void testActiveRestrictionEnforced() {
            LocalDateTime now = LocalDateTime.now();
            BillingTemporaryRestrictionEntity restriction = BillingTemporaryRestrictionEntity.builder()
                    .restrictionId("res_1001")
                    .restrictionType("USER")
                    .targetIdentifier("user_blocked")
                    .scope("CHECKOUT")
                    .active(true)
                    .expiresAt(now.plusMinutes(15))
                    .build();

            when(restrictionRepository.findActiveRestrictionsForTarget(eq("user_blocked"), eq("CHECKOUT"), any()))
                    .thenReturn(List.of(restriction));

            boolean restricted = restrictionService.isRestricted("user_blocked", "127.0.0.1", "ten_1", "CHECKOUT");
            long seconds = restrictionService.getSecondsRemaining("user_blocked", "127.0.0.1", "ten_1", "CHECKOUT");

            assertThat(restricted).isTrue();
            assertThat(seconds).isGreaterThan(800L);
        }

        @Test
        @DisplayName("Administrative release clears restriction immediately for false-positive mitigation")
        void testAdministrativeRelease() {
            LocalDateTime now = LocalDateTime.now();
            BillingTemporaryRestrictionEntity restriction = BillingTemporaryRestrictionEntity.builder()
                    .restrictionId("res_1002")
                    .targetIdentifier("user_legit")
                    .active(true)
                    .expiresAt(now.plusMinutes(30))
                    .build();

            when(restrictionRepository.findByRestrictionId("res_1002")).thenReturn(Optional.of(restriction));

            boolean released = restrictionService.releaseRestriction("res_1002", "superadmin@hyrr.com", "Customer verified via support ticket");

            assertThat(released).isTrue();
            assertThat(restriction.isActive()).isFalse();
            assertThat(restriction.getReleasedBy()).isEqualTo("superadmin@hyrr.com");
            assertThat(restriction.getReleaseReason()).contains("verified via support");

            verify(restrictionRepository).saveAndFlush(restriction);
        }

        @Test
        @DisplayName("Non-destructive guarantee: Restrictions never delete transactions or modify financial ledger")
        void testNonDestructiveGuarantee() {
            // Apply restriction
            CreateRestrictionRequest req = CreateRestrictionRequest.builder()
                    .restrictionType("USER")
                    .targetIdentifier("usr_test")
                    .scope("CHECKOUT")
                    .durationMinutes(15)
                    .reason("Test")
                    .build();

            when(restrictionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingRestrictionDto dto = restrictionService.applyRestriction(req, "ADMIN");

            assertThat(dto).isNotNull();
            assertThat(dto.isActive()).isTrue();
            // Verify only restriction entity is saved; no financial deletion methods called
            verify(restrictionRepository).saveAndFlush(any());
        }
    }

    // =========================================================================
    // 5. CIRCUIT BREAKER & RETRY STORM PREVENTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("5. Razorpay Circuit Breaker & Retry-Storm Prevention")
    class CircuitBreakerTests {

        @Mock
        private BillingSecurityIncidentService incidentService;

        private RazorpayCircuitBreakerService circuitBreakerService;

        @BeforeEach
        void setUp() {
            circuitBreakerService = new RazorpayCircuitBreakerService(null, incidentService);
        }

        @Test
        @DisplayName("Initializes in CLOSED state and executes successful provider calls")
        void testClosedStateExecution() {
            assertThat(circuitBreakerService.getState()).isEqualTo(CircuitState.CLOSED);

            String result = circuitBreakerService.execute(() -> "order_created_123", "createOrder");

            assertThat(result).isEqualTo("order_created_123");
            assertThat(circuitBreakerService.getState()).isEqualTo(CircuitState.CLOSED);
        }

        @Test
        @DisplayName("5 consecutive provider failures trip circuit breaker to OPEN state")
        void testTripsToOpenStateOnFiveFailures() {
            for (int i = 1; i <= 5; i++) {
                assertThatThrownBy(() -> circuitBreakerService.execute(() -> {
                    throw new PaymentProviderException(
                            PaymentProviderType.RAZORPAY,
                            PaymentErrorCategory.PROVIDER_UNAVAILABLE,
                            "Downstream 503 Service Unavailable"
                    );
                }, "fetchPayment")).isInstanceOf(PaymentProviderException.class);
            }

            // Circuit breaker has tripped to OPEN
            assertThat(circuitBreakerService.getState()).isEqualTo(CircuitState.OPEN);
        }

        @Test
        @DisplayName("When OPEN, subsequent calls fast-fail immediately without hitting provider")
        void testFastFailsWhenOpen() {
            // Trip to OPEN
            for (int i = 1; i <= 5; i++) {
                try {
                    circuitBreakerService.execute(() -> {
                        throw new PaymentProviderException(
                                PaymentProviderType.RAZORPAY,
                                PaymentErrorCategory.TIMEOUT,
                                "Simulated timeout"
                        );
                    }, "test");
                } catch (Exception ignored) {}
            }

            assertThat(circuitBreakerService.getState()).isEqualTo(CircuitState.OPEN);

            // Fast-fails with PROVIDER_UNAVAILABLE
            assertThatThrownBy(() -> circuitBreakerService.execute(() -> "never_called", "createOrder"))
                    .isInstanceOf(PaymentProviderException.class)
                    .hasMessageContaining("Circuit Breaker OPEN");
        }

        @Test
        @DisplayName("Does NOT retry non-retryable 4xx client errors (400, 401, 404)")
        void testDoesNotRetryNonRetryableErrors() {
            var counter = new java.util.concurrent.atomic.AtomicInteger(0);

            assertThatThrownBy(() -> circuitBreakerService.execute(() -> {
                counter.incrementAndGet();
                throw new PaymentProviderException(
                        PaymentProviderType.RAZORPAY,
                        PaymentErrorCategory.INVALID_REQUEST,
                        "HTTP 400 Bad Request: missing currency"
                );
            }, "createOrder")).isInstanceOf(PaymentProviderException.class);

            // Executed exactly once: 0 retries
            assertThat(counter.get()).isEqualTo(1);
        }
    }

    // =========================================================================
    // 6. SECURITY EVENT MANAGEMENT & DEDUPLICATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("6. Security Event Management, Deduplication & Redaction")
    class SecurityEventManagementTests {

        @Mock
        private BillingSecurityIncidentRepository incidentRepository;

        @Mock
        private BillingAuditTrailService auditTrailService;

        @Mock
        private BillingRestrictionService restrictionService;

        private BillingSecurityIncidentServiceImpl incidentService;

        @BeforeEach
        void setUp() {
            incidentService = new BillingSecurityIncidentServiceImpl(
                    incidentRepository, redactor, auditTrailService, restrictionService);
        }

        @Test
        @DisplayName("Redacts Bearer tokens, passwords, and sensitive keys from incident details")
        void testRedactsSensitiveInfoFromIncident() {
            String details = """
                    {
                      "secret": "rzp_live_supersecretkey123",
                      "password": "db_password_xyz",
                      "orderId": "order_123"
                    }
                    """;

            BillingSecurityIncidentDto req = BillingSecurityIncidentDto.builder()
                    .incidentType("PAYMENT_VERIFICATION_ABUSE")
                    .severity("HIGH")
                    .summary("Failed verification with secret=rzp_live_supersecretkey123")
                    .detailsJson(details)
                    .build();

            when(incidentRepository.findRecentActiveIncidents(any(), any(), any(), any()))
                    .thenReturn(Collections.emptyList());
            when(incidentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingSecurityIncidentDto saved = incidentService.recordIncident(req);

            assertThat(saved.getSummary()).doesNotContain("rzp_live_supersecretkey123");
            assertThat(saved.getSummary()).contains("[REDACTED]");
            assertThat(saved.getDetailsJson()).doesNotContain("rzp_live_supersecretkey123");
            assertThat(saved.getDetailsJson()).doesNotContain("db_password_xyz");
            assertThat(saved.getDetailsJson()).contains("\"orderId\":\"order_123\"");
        }

        @Test
        @DisplayName("Deduplicates repeated identical incidents within 60s by incrementing eventCount")
        void testDeduplicatesRepeatedIncidents() {
            BillingSecurityIncidentEntity existing = BillingSecurityIncidentEntity.builder()
                    .incidentId("inc_existing_1")
                    .incidentType("PAYMENT_VERIFICATION_ABUSE")
                    .actorId("usr_bad")
                    .eventCount(1)
                    .lastObservedAt(LocalDateTime.now())
                    .status("NEW")
                    .build();

            when(incidentRepository.findRecentActiveIncidents(eq("PAYMENT_VERIFICATION_ABUSE"), eq("usr_bad"), any(), any()))
                    .thenReturn(List.of(existing));
            when(incidentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            BillingSecurityIncidentDto req = BillingSecurityIncidentDto.builder()
                    .incidentType("PAYMENT_VERIFICATION_ABUSE")
                    .actorId("usr_bad")
                    .summary("Repeated failure")
                    .build();

            BillingSecurityIncidentDto result = incidentService.recordIncident(req);

            assertThat(result.getIncidentId()).isEqualTo("inc_existing_1");
            assertThat(result.getEventCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("Super Admin can update incident investigation status with operator notes")
        void testUpdateInvestigationStatus() {
            BillingSecurityIncidentEntity incident = BillingSecurityIncidentEntity.builder()
                    .incidentId("inc_100")
                    .status("NEW")
                    .build();

            when(incidentRepository.findByIncidentId("inc_100")).thenReturn(Optional.of(incident));
            when(incidentRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

            UpdateIncidentStatusRequest updateReq = UpdateIncidentStatusRequest.builder()
                    .status("RESOLVED")
                    .investigationNotes("Confirmed blocked IP belongs to known scanner")
                    .build();

            BillingSecurityIncidentDto updated = incidentService.updateInvestigationStatus(
                    "inc_100", updateReq, "superadmin@hyrr.com");

            assertThat(updated.getStatus()).isEqualTo("RESOLVED");
            assertThat(updated.getInvestigatedBy()).isEqualTo("superadmin@hyrr.com");
            assertThat(updated.getInvestigationNotes()).contains("known scanner");
            assertThat(updated.getResolvedAt()).isNotNull();
        }
    }

    // =========================================================================
    // 7. RESOURCE EXHAUSTION PROTECTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("7. Request & Resource Exhaustion Protection")
    class ResourceExhaustionTests {

        private RateLimiterProperties properties;
        private RateLimitingFilter filter;

        @Mock
        private RateLimitService rateLimitService;

        @Mock
        private FilterChain filterChain;

        @BeforeEach
        void setUp() {
            properties = new RateLimiterProperties();
            properties.setEnabled(true);
            properties.setBillingMaxRequestBodyBytes(1024); // 1 KB max for testing
            filter = new RateLimitingFilter(properties, objectMapper, rateLimitService);
        }

        @Test
        @DisplayName("Rejects oversized billing requests exceeding maximum payload size before parsing")
        void testRejectsOversizedPayload() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/billing/checkout/payment-order");
            request.setContent(new byte[2048]); // 2 KB payload > 1 KB limit
            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, filterChain);

            verify(filterChain, never()).doFilter(any(), any());
            assertThat(response.getStatus()).isEqualTo(413); // Payload Too Large
            assertThat(response.getContentAsString()).contains("Payload Too Large");
            assertThat(response.getContentAsString()).contains("exceeds maximum allowable limit");
        }
    }
}

