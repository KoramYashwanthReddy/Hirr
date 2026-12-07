package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 10 — Gateway JWT Validation & Header Sanitization Test Suite.
 * Validates cryptographic signature verification, expiration, malformed tokens,
 * role-based authority enforcement at the perimeter, untrusted header stripping,
 * and authoritative identity propagation.
 */
@SpringBootTest(classes = GatewayServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 10 — Gateway JWT Validation & Header Sanitization Verification")
class GatewayJwtValidationAndHeaderSanitizationTest {

    private static final String TEST_SECRET = "your_jwt_secret_key_minimum_256_bits_for_hmac_sha_test";
    private static final String ATTACKER_SECRET = "attacker_secret_key_minimum_256_bits_for_forged_signatures";

    @Autowired
    private GatewayJwtValidator jwtValidator;

    @Autowired
    private GatewayHeaderSanitizationFilter sanitizationFilter;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private SecretKey validSigningKey;
    private SecretKey attackerSigningKey;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(sanitizationFilter)
                .build();

        this.validSigningKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        this.attackerSigningKey = Keys.hmacShaKeyFor(ATTACKER_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    private String createToken(String subject, Long userId, String role, Date expiryDate, SecretKey key) {
        var builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .issuer("hyrrapp")
                .audience().add("hyrrapp-api").and()
                .claim("typ", "USER")
                .issuedAt(new Date())
                .expiration(expiryDate)
                .signWith(key);

        if (userId != null) builder.claim("userId", userId);
        if (userId != null) builder.claim("credentialVersion", 0L);
        if (role != null) builder.claim("role", role);

        return builder.compact();
    }

    private String createValidToken(String subject, Long userId, String role) {
        return createToken(subject, userId, role, new Date(System.currentTimeMillis() + 10 * 60 * 1000), validSigningKey);
    }

    // =========================================================================
    // 1. JWT Signature, Algorithm & Expiration Validation Tests
    // =========================================================================

    @Test
    @DisplayName("Protected route rejects missing Authorization header with HTTP 401 GATEWAY_UNAUTHORIZED")
    void testMissingAuthorizationHeaderRejected() throws Exception {
        mockMvc.perform(get("/api/v1/jobs")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Authentication required: Missing or empty Authorization Bearer token"));
    }

    @Test
    @DisplayName("Protected route rejects malformed token with HTTP 401 GATEWAY_UNAUTHORIZED")
    void testMalformedTokenRejected() throws Exception {
        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer not-a-valid-jwt-token-structure")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT token structure is malformed"));
    }

    @Test
    @DisplayName("Protected route rejects token with invalid cryptographic signature with HTTP 401")
    void testForgedSignatureRejected() throws Exception {
        String forgedToken = createToken("forged@example.com", 666L, "ADMIN",
                new Date(System.currentTimeMillis() + 3600000), attackerSigningKey);

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer " + forgedToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT signature verification failed"));
    }

    @Test
    @DisplayName("Protected route rejects expired token with HTTP 401")
    void testExpiredTokenRejected() throws Exception {
        // Expiration in the past (10 minutes ago, exceeds 60s clock skew)
        Date pastDate = new Date(System.currentTimeMillis() - 600000);
        String expiredToken = createToken("expired@example.com", 101L, "USER", pastDate, validSigningKey);

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer " + expiredToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT token has expired"));
    }

    @Test
    @DisplayName("Protected route rejects token missing subject claim with HTTP 401")
    void testMissingSubjectRejected() throws Exception {
        String noSubjectToken = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer("hyrrapp")
                .audience().add("hyrrapp-api").and()
                .claim("typ", "USER")
                .claim("userId", 101L)
                .claim("credentialVersion", 0L)
                .claim("role", "USER")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(validSigningKey)
                .compact();

        mockMvc.perform(get("/api/v1/jobs")
                        .header("Authorization", "Bearer " + noSubjectToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GATEWAY_UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("JWT subject claim is required"));
    }

    @Test
    @DisplayName("Gateway rejects a correctly signed token without the mandatory user-token contract")
    void testMissingUserTokenContractRejected() {
        String tokenWithoutPurpose = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject("candidate@example.com")
                .issuer("hyrrapp")
                .audience().add("hyrrapp-api").and()
                .claim("userId", 101L)
                .claim("credentialVersion", 0L)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(validSigningKey)
                .compact();

        GatewayJwtValidationResult result = jwtValidator.validateToken(tokenWithoutPurpose);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("INVALID_TOKEN_CONTRACT");
    }

    // =========================================================================
    // 2. Public vs. Protected Endpoints & Optional Auth Tests
    // =========================================================================

    @Test
    @DisplayName("Public routes allow unauthenticated requests without Authorization header")
    void testPublicRoutesAllowUnauthenticatedRequests() throws Exception {
        // /api/v1/search/** is registered with authRequired: false
        // Request passes perimeter authentication and reaches router (returns 502 or 503 for unreachable downstream core)
        mockMvc.perform(get("/api/v1/search/talent")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(502, 503))
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.isOneOf("GATEWAY_ROUTING_FAILURE", "CIRCUIT_BREAKER_OPEN")));
    }

    @Test
    @DisplayName("Public route accepts optional valid token and extracts identity without failing")
    void testPublicRouteWithOptionalToken() throws Exception {
        String token = createValidToken("candidate@hyrrapp.com", 202L, "USER");

        mockMvc.perform(get("/api/v1/search/talent")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(502, 503))
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.isOneOf("GATEWAY_ROUTING_FAILURE", "CIRCUIT_BREAKER_OPEN")));
    }

    // =========================================================================
    // 3. Perimeter Role & Authority Enforcement Tests
    // =========================================================================

    @Test
    @DisplayName("Admin route rejects user with insufficient authority with HTTP 403 GATEWAY_FORBIDDEN")
    void testAdminRouteRejectsStandardUser() throws Exception {
        String userToken = createValidToken("regular.user@example.com", 303L, "USER");

        mockMvc.perform(get("/api/admin/dashboard/overview")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GATEWAY_FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Access denied: insufficient authority for route: admin"));
    }

    @Test
    @DisplayName("Admin route authorizes user with ADMIN or SUPER_ADMIN role")
    void testAdminRouteAuthorizesAdminUser() throws Exception {
        String adminToken = createValidToken("admin@hyrrapp.com", 1L, "ADMIN");

        // Role check passes, request reaches forwarder (returns 502 or 503 for unreachable downstream core)
        mockMvc.perform(get("/api/admin/dashboard/overview")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(502, 503))
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.isOneOf("GATEWAY_ROUTING_FAILURE", "CIRCUIT_BREAKER_OPEN")));
    }

    // =========================================================================
    // 4. Header Sanitization & Spoofing Prevention Tests
    // =========================================================================

    @Test
    @DisplayName("Header sanitization filter strips all spoofed identity and internal service headers")
    void testHeaderSanitizationStripsSpoofedIdentity() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
        request.addHeader("X-Internal-Service-Key", "stolen-service-key");
        request.addHeader("X-Caller-Service", "fake-caller");
        request.addHeader("X-Tenant-ID", "tenant-spoof-999");
        request.addHeader("X-User-Id", "1");
        request.addHeader("X-User-Roles", "SUPER_ADMIN");
        request.addHeader("X-Authenticated-User", "hacker@evil.com");
        request.addHeader("X-Auth-Subject", "injected-sub");
        request.addHeader("X-Workspace-Id", "ws-fake-1");
        request.addHeader("Authorization", "Bearer valid-dummy-token");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        sanitizationFilter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        jakarta.servlet.http.HttpServletRequest filtered = (jakarta.servlet.http.HttpServletRequest) chain.getRequest();

        // Verify every untrusted header is completely stripped
        assertThat(filtered.getHeader("X-Internal-Service-Key")).isNull();
        assertThat(filtered.getHeader("X-Caller-Service")).isNull();
        assertThat(filtered.getHeader("X-Tenant-ID")).isNull();
        assertThat(filtered.getHeader("X-User-Id")).isNull();
        assertThat(filtered.getHeader("X-User-Roles")).isNull();
        assertThat(filtered.getHeader("X-Authenticated-User")).isNull();
        assertThat(filtered.getHeader("X-Auth-Subject")).isNull();
        assertThat(filtered.getHeader("X-Workspace-Id")).isNull();

        // Verify legitimate authorization header remains untouched
        assertThat(filtered.getHeader("Authorization")).isEqualTo("Bearer valid-dummy-token");
    }

    // =========================================================================
    // 5. Validator Component Unit Invariants
    // =========================================================================

    @Test
    @DisplayName("Validator extracts authoritative user principal and claims correctly")
    void testValidatorExtractsAuthoritativeClaims() {
        String token = createValidToken("alice@hyrrapp.com", 777L, "RECRUITER");

        GatewayJwtValidationResult result = jwtValidator.validateToken(token);
        assertThat(result.isValid()).isTrue();
        assertThat(result.getPrincipal()).isNotNull();

        GatewayUserPrincipal principal = result.getPrincipal();
        assertThat(principal.getUsername()).isEqualTo("alice@hyrrapp.com");
        assertThat(principal.getUserId()).isEqualTo(777L);
        assertThat(principal.getRole()).isEqualTo("RECRUITER");
        assertThat(principal.hasAnyRole(List.of("RECRUITER", "COMPANY_ADMIN"))).isTrue();
        assertThat(principal.hasAnyRole(List.of("ADMIN", "SUPER_ADMIN"))).isFalse();
    }
}
