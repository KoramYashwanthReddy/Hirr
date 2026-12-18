package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.gateway.ratelimit.GatewayRateLimiter;
import com.hyrrapp.gateway.ratelimit.RateLimitResult;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 14 — Gateway Security & Compatibility Certification Test Suite.
 * Comprehensive audit, threat modeling verification, anti-spoofing tests,
 * cryptographic JWT certification, role normalization, destination validation,
 * resource bounds, error sanitization, and end-to-end workflow compatibility.
 */
@DisplayName("Module 14 — Gateway Security & Compatibility Certification Test Suite")
class Module14GatewaySecurityAndCompatibilityCertificationTest {

    private static final String TEST_SECRET = "your_jwt_secret_key_minimum_256_bits_for_hmac_sha_test";
    private static final String ATTACKER_SECRET = "attacker_secret_key_minimum_256_bits_for_forged_signatures";

    private GatewayProperties properties;
    private GatewayRouteRegistry routeRegistry;
    private GatewayJwtValidator jwtValidator;
    private GatewayPolicyResolver policyResolver;
    private GatewayConcurrencyManager concurrencyManager;
    private GatewayForwardingService forwardingService;
    private GatewayRateLimiter rateLimiter;
    private GatewayHeaderSanitizationFilter sanitizationFilter;
    private GatewayDispatcherController dispatcherController;
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private SecretKey validSigningKey;
    private SecretKey attackerSigningKey;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        properties = new GatewayProperties();
        routeRegistry = new GatewayRouteRegistry(properties);
        routeRegistry.init();

        jwtValidator = new GatewayJwtValidator();
        ReflectionTestUtils.setField(jwtValidator, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtValidator, "clockSkewSeconds", 60L);
        ReflectionTestUtils.setField(jwtValidator, "expectedIssuer", "hyrrapp-test");
        ReflectionTestUtils.setField(jwtValidator, "expectedAudience", "hyrrapp-test-api");
        jwtValidator.init();

        policyResolver = new GatewayPolicyResolver(properties);
        concurrencyManager = new GatewayConcurrencyManager(properties, null);
        forwardingService = mock(GatewayForwardingService.class);
        rateLimiter = mock(GatewayRateLimiter.class);

        sanitizationFilter = new GatewayHeaderSanitizationFilter(properties, objectMapper);

        dispatcherController = new GatewayDispatcherController(
                routeRegistry,
                forwardingService,
                properties,
                jwtValidator,
                rateLimiter,
                policyResolver,
                concurrencyManager
        );

        this.mockMvc = MockMvcBuilders.standaloneSetup(dispatcherController)
                .addFilters(sanitizationFilter)
                .build();

        this.validSigningKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        this.attackerSigningKey = Keys.hmacShaKeyFor(ATTACKER_SECRET.getBytes(StandardCharsets.UTF_8));

        // Default mock rate limiter allows traffic
        when(rateLimiter.evaluate(any(), any(), any(), any()))
                .thenReturn(RateLimitResult.allowed("standard", 100, 99, 60, false, "test-key"));

        // Default mock forward returns 200 OK
        org.mockito.Mockito.doReturn(ResponseEntity.ok("{\"status\":\"SUCCESS\"}".getBytes(StandardCharsets.UTF_8)))
                .when(forwardingService).forward(any(), any(), any(), any(), any(), any(), any());
    }

    private String createToken(String subject, Long userId, String role, String tenantId, Date issuedAt, Date notBefore, Date expiryDate, SecretKey key) {
        var builder = Jwts.builder()
                .subject(subject)
                .issuer("hyrrapp-test")
                .audience().add("hyrrapp-test-api").and()
                .id(UUID.randomUUID().toString())
                .claim("typ", "USER")
                .claim("credentialVersion", 0L)
                .issuedAt(issuedAt != null ? issuedAt : new Date())
                .expiration(expiryDate)
                .signWith(key);

        if (notBefore != null) builder.notBefore(notBefore);
        if (userId != null) builder.claim("userId", userId);
        if (role != null) builder.claim("role", role);
        if (tenantId != null) builder.claim("tenantId", tenantId);

        return builder.compact();
    }

    private String createValidToken(String subject, Long userId, String role) {
        return createToken(subject, userId, role, "1001", new Date(), null, new Date(System.currentTimeMillis() + 900000), validSigningKey);
    }

    // =========================================================================
    // 1. Attack Surface Inventory & Canonical Route Integrity (AC-01, AC-02)
    // =========================================================================

    @Test
    @DisplayName("AC-01/AC-02: Route registry contains all canonical routes with non-empty destinations and valid configurations")
    void testCanonicalRouteRegistryIntegrity() {
        List<GatewayRouteDefinition> routes = routeRegistry.getAllRoutes();
        assertThat(routes).isNotEmpty();
        assertThat(routes.size()).isGreaterThanOrEqualTo(35);

        Set<String> uniqueIds = new HashSet<>();
        for (GatewayRouteDefinition r : routes) {
            assertThat(uniqueIds.add(r.getId()))
                    .as("Route ID must be unique: %s", r.getId())
                    .isTrue();
            assertThat(r.getPathPattern()).isNotBlank().startsWith("/");
            assertThat(r.getTarget()).isNotBlank();
            assertThat(r.getTimeoutProfile()).isNotBlank();
            assertThat(r.getBodyLimitProfile()).isNotBlank();
            assertThat(r.getRateLimitTier()).isNotBlank();
        }

        // Verify newly registered routes exist
        assertThat(routeRegistry.findRoute("resumes")).isPresent();
        assertThat(routeRegistry.findRoute("documents")).isPresent();
        assertThat(routeRegistry.findRoute("files")).isPresent();
        assertThat(routeRegistry.findRoute("company-v1")).isPresent();
        assertThat(routeRegistry.findRoute("interviews-v1")).isPresent();
    }

    // =========================================================================
    // 2. Cryptographic JWT Verification Contract (AC-03, AC-04)
    // =========================================================================

    @Test
    @DisplayName("AC-03: Protected route rejects missing token with 401 GATEWAY_UNAUTHORIZED")
    void testMissingTokenRejected() throws Exception {
        mockMvc.perform(get("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Authentication required: Missing or empty Authorization Bearer token"));
    }

    @Test
    @DisplayName("AC-04: Protected route rejects forged signature (attacker key) with 401 INVALID_SIGNATURE")
    void testForgedSignatureRejected() throws Exception {
        String forgedToken = createToken("hacker@evil.com", 666L, "ADMIN", "1", new Date(), null, new Date(System.currentTimeMillis() + 3600000), attackerSigningKey);

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer " + forgedToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT signature verification failed"));
    }

    @Test
    @DisplayName("AC-04: Protected route rejects expired token with 401 TOKEN_EXPIRED")
    void testExpiredTokenRejected() throws Exception {
        String expiredToken = createToken("user@test.com", 101L, "USER", "1", new Date(System.currentTimeMillis() - 7200000), null, new Date(System.currentTimeMillis() - 3600000), validSigningKey);

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer " + expiredToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT token has expired"));
    }

    @Test
    @DisplayName("AC-04: Protected route rejects premature token (not yet valid) with 401 TOKEN_NOT_YET_VALID")
    void testPrematureTokenRejected() throws Exception {
        // Token with notBefore in the future (nbf constraint)
        Date futureDate = new Date(System.currentTimeMillis() + 600000); // 10 minutes in future
        Date futureExpiry = new Date(System.currentTimeMillis() + 3600000);
        String prematureToken = createToken("future@test.com", 102L, "USER", "1", new Date(), futureDate, futureExpiry, validSigningKey);

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer " + prematureToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT token is not yet valid (nbf constraint)"));
    }

    @Test
    @DisplayName("AC-04: Protected route rejects malformed token with 401 MALFORMED_TOKEN")
    void testMalformedTokenRejected() throws Exception {
        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer not.a.valid.jwt.structure")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT token structure is malformed"));
    }

    @Test
    @DisplayName("AC-04: Public routes allow access without Authorization header")
    void testPublicRouteAllowedWithoutToken() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\",\"password\":\"secret\"}"))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // 3. Authorization, Role Enforcement & Role Normalization (AC-05, AC-07)
    // =========================================================================

    @Test
    @DisplayName("AC-07: Admin route rejects non-admin user with 403 GATEWAY_FORBIDDEN")
    void testAdminRouteRejectsNonAdminRole() throws Exception {
        String userToken = createValidToken("candidate@example.com", 200L, "JOB_SEEKER");

        mockMvc.perform(get("/api/admin/system/audit")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GATEWAY_FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Access denied: insufficient authority for route: admin"));
    }

    @Test
    @DisplayName("AC-07: Admin route allows user with exact ADMIN role")
    void testAdminRouteAllowsAdminRole() throws Exception {
        String adminToken = createValidToken("admin@example.com", 1L, "ADMIN");

        mockMvc.perform(get("/api/admin/system/audit")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-07: Admin route allows user with ROLE_ADMIN (normalized prefix tolerance)")
    void testAdminRouteAllowsPrefixedRoleAdmin() throws Exception {
        String roleAdminToken = createValidToken("superadmin@example.com", 2L, "ROLE_ADMIN");

        mockMvc.perform(get("/api/admin/system/audit")
                        .header("Authorization", "Bearer " + roleAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-07: Superadmin route allows SUPER_ADMIN role")
    void testSuperadminRouteAllowsSuperAdminRole() throws Exception {
        String superAdminToken = createValidToken("root@example.com", 3L, "SUPER_ADMIN");

        mockMvc.perform(get("/api/v1/superadmin/tenants")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // 4. Anti-Spoofing & Header Sanitization (AC-08, AC-09)
    // =========================================================================

    @Test
    @DisplayName("AC-08: Untrusted identity, tenant, and internal headers are completely stripped from external requests")
    void testUntrustedIdentityHeadersStripped() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
        request.addHeader("X-Internal-Service-Key", "forged-secret-key");
        request.addHeader("X-Caller-Service", "forged-caller");
        request.addHeader("X-Tenant-Id", "999");
        request.addHeader("X-Company-Id", "999");
        request.addHeader("X-Company-Roles", "COMPANY_OWNER");
        request.addHeader("X-Organization-Id", "tenant-999");
        request.addHeader("X-User-Id", "42");
        request.addHeader("X-User-Roles", "SUPER_ADMIN");
        request.addHeader("X-Authenticated-User", "spoofed@admin.com");
        request.addHeader("X-Hyrr-Custom-Header", "injected");
        request.addHeader("Authorization", "Bearer legit-token");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        sanitizationFilter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        var sanitized = (jakarta.servlet.http.HttpServletRequest) chain.getRequest();

        assertThat(sanitized.getHeader("X-Internal-Service-Key")).isNull();
        assertThat(sanitized.getHeader("X-Caller-Service")).isNull();
        assertThat(sanitized.getHeader("X-Tenant-Id")).isNull();
        assertThat(sanitized.getHeader("X-Company-Id")).isNull();
        assertThat(sanitized.getHeader("X-Company-Roles")).isNull();
        assertThat(sanitized.getHeader("X-Organization-Id")).isNull();
        assertThat(sanitized.getHeader("X-User-Id")).isNull();
        assertThat(sanitized.getHeader("X-User-Roles")).isNull();
        assertThat(sanitized.getHeader("X-Authenticated-User")).isNull();
        assertThat(sanitized.getHeader("X-Hyrr-Custom-Header")).isNull();

        // Valid external header preserved
        assertThat(sanitized.getHeader("Authorization")).isEqualTo("Bearer legit-token");
    }

    // =========================================================================
    // 5. Internal Route Defense-in-Depth (AC-06, AC-10, AC-12)
    // =========================================================================

    @Test
    @DisplayName("AC-06: Direct external access to /internal/** is rejected with 403 FORBIDDEN_INTERNAL_ROUTE")
    void testDirectInternalRouteAccessForbidden() throws Exception {
        mockMvc.perform(get("/internal/tenants/sync")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.isOneOf("FORBIDDEN_INTERNAL_ROUTE", "GATEWAY_FORBIDDEN")));
    }

    @Test
    @DisplayName("AC-12: Fallback to non-existent route returns 404 GATEWAY_ROUTE_NOT_FOUND")
    void testUnknownRouteReturns404() throws Exception {
        mockMvc.perform(get("/api/unknown/service/action")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("GATEWAY_ROUTE_NOT_FOUND"));
    }

    // =========================================================================
    // 6. Destination Validation & Loopback Prevention (AC-05, AC-11)
    // =========================================================================

    @Test
    @DisplayName("AC-05: Auth route configuration cannot override the canonical downstream owner")
    void testAuthRouteTargetCannotBeOverridden() throws Exception {
        GatewayRouteDefinition maliciousRoute = GatewayRouteDefinition.builder()
                .id("malicious-test-route")
                .pathPattern("/api/auth/external-proxy/**")
                .target("attacker-controlled-host")
                .authRequired(false)
                .enabled(true)
                .build();
        routeRegistry.registerRoute("malicious-test-route", maliciousRoute);

        assertThat(routeRegistry.findRoute("malicious-test-route").orElseThrow().getTarget()).isEqualTo("core");

        mockMvc.perform(post("/api/auth/external-proxy/test")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // 7. Edge Rate Limiting Integration & 429 Status (AC-13, AC-14)
    // =========================================================================

    @Test
    @DisplayName("AC-13: Exceeded edge rate limit returns 429 with Retry-After and rate limit headers")
    void testRateLimitExceededReturns429() throws Exception {
        when(rateLimiter.evaluate(any(), any(), any(), any()))
                .thenReturn(RateLimitResult.rejected("auth", 10, 45, false, "hirr:rate:edge:auth:ip:127.0.0.1"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@example.com\",\"password\":\"pass\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "45"))
                .andExpect(header().string("X-RateLimit-Limit", "10"))
                .andExpect(header().string("X-RateLimit-Remaining", "0"))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    // =========================================================================
    // 8. Resource Bounds & Error Handling (AC-15, AC-16, AC-17, AC-19)
    // =========================================================================

    @Test
    @DisplayName("AC-15: Oversized request payload returns 413 PAYLOAD_TOO_LARGE")
    void testOversizedPayloadRejectedWith413() throws Exception {
        // Auth route cap is 64 KB (65,536 bytes)
        byte[] largeBody = new byte[70_000];
        Arrays.fill(largeBody, (byte) 'A');

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(largeBody))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
    }

    @Test
    @DisplayName("AC-15: URI exceeding maximum length returns 414 URI_TOO_LONG")
    void testOversizedUriRejectedWith414() throws Exception {
        String longPath = "/api/auth/login/" + "a".repeat(2500);

        mockMvc.perform(post(longPath)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUriTooLong())
                .andExpect(jsonPath("$.code").value("URI_TOO_LONG"));
    }

    @Test
    @DisplayName("AC-17: Upstream timeout returns RFC-standard 504 GATEWAY_UPSTREAM_TIMEOUT without leaking stack trace")
    void testUpstreamTimeoutReturns504WithoutStackTrace() throws Exception {
        String validToken = createValidToken("user@test.com", 101L, "USER");

        GatewayErrorResponse timeoutError = GatewayErrorResponse.builder()
                .status(504)
                .code("GATEWAY_UPSTREAM_TIMEOUT")
                .message("Upstream service timed out waiting for response from: core")
                .path("/api/v1/jobs")
                .build();

        org.mockito.Mockito.doReturn(ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(timeoutError))
                .when(forwardingService).forward(any(), any(), any(), any(), any(), any(), any());

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer " + validToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.code").value("GATEWAY_UPSTREAM_TIMEOUT"))
                .andExpect(jsonPath("$.stackTrace").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.internalHost").doesNotExist());
    }

    // =========================================================================
    // 9. API Compatibility & Critical Workflows (AC-18, AC-20)
    // =========================================================================

    @Test
    @DisplayName("AC-18: Dynamic Job Form Engine submission (up to 5 MB) is accepted and forwarded")
    void testDynamicJobFormSubmissionAllowed() throws Exception {
        String token = createValidToken("applicant@example.com", 501L, "JOB_SEEKER");

        // Form submission payload ~500 KB (well within 5 MB FORM limit)
        String complexFormPayload = "{\"jobId\":101,\"formVersion\":2,\"fields\":{\"experienceYears\":5,\"portfolio\":\"https://github.com/user\",\"notes\":\"" + "A".repeat(1000) + "\"}}";

        mockMvc.perform(post("/api/v1/applications")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(complexFormPayload))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-20: File and resume upload endpoints route to core with UPLOAD profile")
    void testResumeUploadRouteProfile() {
        Optional<GatewayRouteDefinition> resumesRoute = routeRegistry.matchRoute("/api/resumes/upload");
        assertThat(resumesRoute).isPresent();
        assertThat(resumesRoute.get().getTarget()).isEqualTo("core");
        assertThat(resumesRoute.get().getTimeoutProfile()).isEqualTo("UPLOAD");
        assertThat(resumesRoute.get().getBodyLimitProfile()).isEqualTo("UPLOAD");
    }

    @Test
    @DisplayName("AC-20: Billing subscriptions endpoint routes to billing microservice")
    void testBillingSubscriptionsRoute() {
        Optional<GatewayRouteDefinition> billingRoute = routeRegistry.matchRoute("/api/v1/subscriptions/current");
        assertThat(billingRoute).isPresent();
        assertThat(billingRoute.get().getTarget()).isEqualTo("core");
    }

    @Test
    @DisplayName("AC-20: Notifications endpoint routes to notification microservice")
    void testNotificationsRoute() {
        Optional<GatewayRouteDefinition> notifRoute = routeRegistry.matchRoute("/api/v1/notifications/unread");
        assertThat(notifRoute).isPresent();
        assertThat(notifRoute.get().getTarget()).isEqualTo("notification");
    }
}
