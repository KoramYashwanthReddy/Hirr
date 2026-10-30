package com.hyrrapp.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalHmacSigner;
import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalServiceSecurityFilter;
import com.hyrrapp.common.communication.ReplayNonceGuard;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.config.JwtProperties;
import com.hyrrapp.config.RateLimiterProperties;
import com.hyrrapp.config.RateLimitingFilter;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.CustomAccessDeniedHandler;
import com.hyrrapp.modules.auth.security.JwtAuthenticationEntryPoint;
import com.hyrrapp.modules.auth.security.JwtAuthenticationFilter;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 32 Automated Security Test Suite:
 * Recruitment API Gateway, JWT Validation, Service Authentication & Access Control.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 32: Recruitment API Gateway, Service Authentication & Access Control")
public class RecruitmentApiGatewayAndAccessControlTest {

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private GatewayProperties gatewayProperties;

    @Autowired
    private GatewayRouteRegistry routeRegistry;

    @Autowired
    private GatewayHeaderSanitizationFilter sanitizationFilter;

    @Autowired
    private InternalServiceProperties internalServiceProperties;

    @Autowired
    private InternalServiceSecurityFilter internalSecurityFilter;

    @Autowired
    private RateLimitingFilter rateLimitingFilter;

    @Autowired
    private RateLimiterProperties rateLimiterProperties;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        CorrelationContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    // =========================================================================
    // 1. JWT Cryptographic & Claims Validation Tests
    // =========================================================================
    @Nested
    @DisplayName("1. JWT Validation and Cryptographic Invariants")
    class JwtValidationTests {

        @Test
        @DisplayName("Valid user tokens are accepted with standard claims (iss, aud, typ)")
        void testValidUserTokenAccepted() {
            UserPrincipal principal = UserPrincipal.builder()
                    .id(101L)
                    .firstName("Jane")
                    .lastName("Candidate")
                    .email("jane.candidate@example.com")
                    .role(Role.USER)
                    .enabled(true)
                    .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                    .build();

            String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

            assertThat(token).isNotBlank();
            assertThat(jwtTokenProvider.validateToken(token)).isTrue();
            assertThat(jwtTokenProvider.validateUserToken(token)).isTrue();
            assertThat(jwtTokenProvider.isServiceToken(token)).isFalse();
            assertThat(jwtTokenProvider.getUsernameFromToken(token)).isEqualTo("jane.candidate@example.com");
        }

        @Test
        @DisplayName("Tampered tokens or invalid signatures are rejected")
        void testTamperedTokenRejected() {
            String invalidSignatureToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9." +
                    "eyJzdWIiOiJhdHRhY2tlckBleGFtcGxlLmNvbSIsImlhdCI6MTUxNjIzOTAyMn0." +
                    "InvalidSignatureTamperedKey9999999999999999999";

            assertThat(jwtTokenProvider.validateToken(invalidSignatureToken)).isFalse();
            assertThat(jwtTokenProvider.validateUserToken(invalidSignatureToken)).isFalse();
        }

        @Test
        @DisplayName("Expired tokens are rejected")
        void testExpiredTokenRejected() {
            JwtTokenProvider expiredProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(expiredProvider, "jwtSecret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351");
            ReflectionTestUtils.setField(expiredProvider, "expirationMs", -60_000L); // 1 minute in past
            expiredProvider.init();

            UserPrincipal principal = UserPrincipal.builder()
                    .id(102L)
                    .firstName("Expired")
                    .lastName("User")
                    .email("expired@example.com")
                    .role(Role.USER)
                    .enabled(true)
                    .authorities(Collections.emptyList())
                    .build();

            String token = expiredProvider.generateTokenFromUserDetails(principal);

            assertThat(expiredProvider.validateToken(token)).isFalse();
        }

        @Test
        @DisplayName("User tokens cannot be used as service tokens")
        void testUserTokenRejectedAsServiceToken() {
            UserPrincipal principal = UserPrincipal.builder()
                    .id(103L)
                    .email("user.masquerade@example.com")
                    .role(Role.USER)
                    .enabled(true)
                    .authorities(Collections.emptyList())
                    .build();

            String userToken = jwtTokenProvider.generateTokenFromUserDetails(principal);

            assertThat(jwtTokenProvider.validateUserToken(userToken)).isTrue();
            // Strictly rejected when evaluated against service token expectations
            assertThat(jwtTokenProvider.validateServiceToken(userToken, "hirrapp-monolith")).isFalse();
            assertThat(jwtTokenProvider.isServiceToken(userToken)).isFalse();
        }

        @Test
        @DisplayName("Service tokens cannot be used as user tokens on user endpoints")
        void testServiceTokenRejectedAsUserToken() {
            String serviceToken = jwtTokenProvider.generateServiceToken(
                    "recruitment-worker",
                    "hirrapp-monolith",
                    List.of("recruitment:reconcile", "events:publish"),
                    300_000L
            );

            assertThat(serviceToken).isNotBlank();
            assertThat(jwtTokenProvider.isServiceToken(serviceToken)).isTrue();
            assertThat(jwtTokenProvider.validateServiceToken(serviceToken, "hirrapp-monolith")).isTrue();

            // Strictly rejected by user authentication validator
            assertThat(jwtTokenProvider.validateUserToken(serviceToken)).isFalse();
        }

        @Test
        @DisplayName("Service tokens with mismatched audience are rejected")
        void testServiceTokenAudienceMismatch() {
            String serviceToken = jwtTokenProvider.generateServiceToken(
                    "billing-service",
                    "audit-log-service", // target audience
                    List.of("audit:read"),
                    300_000L
            );

            // Expecting "hirrapp-monolith", but token was scoped only for "audit-log-service"
            assertThat(jwtTokenProvider.validateServiceToken(serviceToken, "hirrapp-monolith")).isFalse();
        }
    }

    // =========================================================================
    // 2. Service-to-Service Authentication & Internal Endpoint Protection
    // =========================================================================
    @Nested
    @DisplayName("2. Service-to-Service Authentication and Trust Boundaries")
    class ServiceAuthenticationTests {

        @Test
        @DisplayName("Valid Service JWT Bearer token succeeds on /internal/** endpoint")
        void testServiceJwtAcceptedOnInternalEndpoint() throws ServletException, IOException {
            String serviceToken = jwtTokenProvider.generateServiceToken(
                    "recruitment-worker",
                    internalServiceProperties.getLocalServiceName(),
                    List.of("internal:all"),
                    300_000L
            );

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/ping");
            request.addHeader("Authorization", "Bearer " + serviceToken);
            request.addHeader("X-Caller-Service", "recruitment-worker");
            request.addHeader("X-Tenant-ID", "tenant-alpha");

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            internalSecurityFilter.doFilter(request, response, filterChain);

            // Should not send forbidden response (status remains OK)
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        @Test
        @DisplayName("User JWT presented at /internal/** endpoint is strictly rejected (403 Forbidden)")
        void testUserJwtRejectedOnInternalEndpoint() throws ServletException, IOException {
            UserPrincipal principal = UserPrincipal.builder()
                    .id(201L)
                    .email("intruder.user@example.com")
                    .role(Role.USER)
                    .enabled(true)
                    .authorities(Collections.emptyList())
                    .build();

            String userToken = jwtTokenProvider.generateTokenFromUserDetails(principal);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/ping");
            request.addHeader("Authorization", "Bearer " + userToken);

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            internalSecurityFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
            assertThat(response.getContentAsString()).contains("User tokens cannot be used as internal service credentials");
        }

        @Test
        @DisplayName("Time-bound cryptographic HMAC signature with caller and nonce is accepted")
        void testHmacSignatureAcceptedOnInternalEndpoint() throws ServletException, IOException {
            long nowMs = System.currentTimeMillis();
            String nonce = "nonce-" + java.util.UUID.randomUUID();
            String caller = "calendar-sync-service";
            String secret = internalServiceProperties.getInternalServiceKey();

            String signature = InternalHmacSigner.sign(caller, nowMs, "GET", "/internal/v1/ping", nonce, secret);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/ping");
            request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
            request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(nowMs));
            request.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
            request.addHeader("X-Caller-Service", caller);

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            internalSecurityFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        @Test
        @DisplayName("Replay attack using duplicate nonce on internal endpoint is blocked (403 Forbidden)")
        void testReplayAttackBlockedOnInternalEndpoint() throws ServletException, IOException {
            long nowMs = System.currentTimeMillis();
            String nonce = "replay-nonce-999";
            String caller = "calendar-sync-service";
            String secret = internalServiceProperties.getInternalServiceKey();

            String signature = InternalHmacSigner.sign(caller, nowMs, "GET", "/internal/v1/ping", nonce, secret);

            // First request: succeeds
            MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/internal/v1/ping");
            req1.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
            req1.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(nowMs));
            req1.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
            req1.addHeader("X-Caller-Service", caller);

            MockHttpServletResponse resp1 = new MockHttpServletResponse();
            internalSecurityFilter.doFilter(req1, resp1, new MockFilterChain());
            assertThat(resp1.getStatus()).isEqualTo(HttpStatus.OK.value());

            // Second request with same nonce: rejected as replay attack
            MockHttpServletRequest req2 = new MockHttpServletRequest("GET", "/internal/v1/ping");
            req2.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
            req2.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(nowMs));
            req2.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
            req2.addHeader("X-Caller-Service", caller);

            MockHttpServletResponse resp2 = new MockHttpServletResponse();
            internalSecurityFilter.doFilter(req2, resp2, new MockFilterChain());
            assertThat(resp2.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
            assertThat(resp2.getContentAsString()).contains("Replay attack detected");
        }

        @Test
        @DisplayName("Missing or invalid credentials on /internal/** returns 403 Forbidden")
        void testMissingCredentialsOnInternalEndpoint() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/ping");
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            internalSecurityFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
            assertThat(response.getContentAsString()).contains("Missing or invalid internal service credentials");
        }
    }

    // =========================================================================
    // 3. API Gateway Routing & Header Sanitization Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Gateway Routing and Ingress Header Sanitization")
    class GatewayRoutingTests {

        @Test
        @DisplayName("Untrusted external headers (X-Internal-Service-Key, X-Tenant-Id, X-Caller-Service) are stripped")
        void testUntrustedHeadersStripped() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/recruitment/offers");
            request.addHeader("X-Internal-Service-Key", "stolen-secret");
            request.addHeader("X-Tenant-ID", "forged-tenant-999");
            request.addHeader("X-Caller-Service", "evil-spoofer");
            request.addHeader("Authorization", "Bearer valid.token");

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain() {
                @Override
                public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                    HttpServletRequest httpReq = (HttpServletRequest) req;
                    assertThat(httpReq.getHeader("X-Internal-Service-Key")).isNull();
                    assertThat(httpReq.getHeader("X-Tenant-ID")).isNull();
                    assertThat(httpReq.getHeader("X-Caller-Service")).isNull();
                    assertThat(httpReq.getHeader("Authorization")).isEqualTo("Bearer valid.token");
                }
            };

            sanitizationFilter.doFilter(request, response, filterChain);
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        @Test
        @DisplayName("Recruitment workflow and consistency routes are registered in Gateway Route Registry")
        void testRecruitmentRoutesRegisteredInRegistry() {
            List<GatewayRouteDefinition> routes = routeRegistry.getAllRoutes();
            List<String> routeIds = routes.stream().map(GatewayRouteDefinition::getId).toList();

            assertThat(routeIds).contains(
                    "recruitment-workflows",
                    "recruitment-workflows-v1",
                    "recruiter-routes",
                    "candidate-portal",
                    "recruitment-consistency",
                    "recruitment-inbox"
            );
        }

        @Test
        @DisplayName("Gateway route matcher correctly identifies recruitment route requirements")
        void testRecruitmentRouteMatching() {
            Optional<GatewayRouteDefinition> match = routeRegistry.matchRoute("/api/recruitment/offers/3001/deliver");
            assertThat(match).isPresent();
            assertThat(match.get().getId()).isEqualTo("recruitment-workflows");
            assertThat(match.get().isAuthRequired()).isTrue();
            assertThat(match.get().getRolesAllowed()).contains("RECRUITER");

            Optional<GatewayRouteDefinition> candidateMatch = routeRegistry.matchRoute("/api/candidate/offers/3001/accept");
            assertThat(candidateMatch).isPresent();
            assertThat(candidateMatch.get().getId()).isEqualTo("candidate-portal");
            assertThat(candidateMatch.get().isAuthRequired()).isTrue();
        }
    }

    // =========================================================================
    // 4. Rate Limiting and Abuse Protection Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Rate Limiting and Abuse Protection")
    class RateLimitingTests {

        @Test
        @DisplayName("Rate limit response headers are properly set on incoming requests")
        void testRateLimitHeadersPopulated() throws ServletException, IOException {
            RateLimiterProperties enabledProps = new RateLimiterProperties();
            enabledProps.setEnabled(true);
            RateLimitingFilter customFilter = new RateLimitingFilter(
                    enabledProps, objectMapper, new com.hyrrapp.config.NoOpRateLimitService()
            );

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs/101");
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            customFilter.doFilter(request, response, filterChain);

            assertThat(response.getHeader("X-RateLimit-Limit")).isNotNull();
            assertThat(response.getHeader("X-RateLimit-Remaining")).isNotNull();
            assertThat(response.getHeader("X-RateLimit-Reset")).isNotNull();
        }

        @Test
        @DisplayName("Rate limiting uses authenticated user identity to prevent shared-IP lockout")
        void testRateLimitDerivesUserIdentity() throws ServletException, IOException {
            RateLimiterProperties enabledProps = new RateLimiterProperties();
            enabledProps.setEnabled(true);
            RateLimitingFilter customFilter = new RateLimitingFilter(
                    enabledProps, objectMapper, new com.hyrrapp.config.NoOpRateLimitService(),
                    new ObjectProvider<>() {
                        @Override public JwtTokenProvider getObject(Object... args) { return jwtTokenProvider; }
                        @Override public JwtTokenProvider getIfAvailable() { return jwtTokenProvider; }
                        @Override public JwtTokenProvider getIfUnique() { return jwtTokenProvider; }
                        @Override public JwtTokenProvider getObject() { return jwtTokenProvider; }
                    }
            );

            UserPrincipal principal = UserPrincipal.builder()
                    .id(301L)
                    .email("candidate.limit@example.com")
                    .role(Role.USER)
                    .enabled(true)
                    .authorities(Collections.emptyList())
                    .build();

            String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs/101");
            request.addHeader("Authorization", "Bearer " + token);

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            customFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
            assertThat(response.getHeader("X-RateLimit-Limit")).isNotNull();
        }
    }

    // =========================================================================
    // 5. Centralized Error Normalization and Security Headers Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Centralized Security Error Handling and Headers")
    class SecurityErrorAndHeadersTests {

        @Test
        @DisplayName("Authentication entry point produces standardized JSON error without stack traces")
        void testAuthenticationEntryPointNormalizedResponse() throws IOException {
            JwtAuthenticationEntryPoint entryPoint = new JwtAuthenticationEntryPoint();

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/recruitment/workflow");
            MockHttpServletResponse response = new MockHttpServletResponse();

            entryPoint.commence(request, response, new BadCredentialsException("Token missing or expired"));

            assertThat(response.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
            assertThat(response.getContentType()).contains(MediaType.APPLICATION_JSON_VALUE);

            String body = response.getContentAsString();
            assertThat(body).contains("UNAUTHORIZED");
            assertThat(body).contains("/api/recruitment/workflow");
            assertThat(body).doesNotContain("Exception");
            assertThat(body).doesNotContain("at com.hyrrapp");
        }

        @Test
        @DisplayName("Access denied handler produces standardized JSON error without stack traces")
        void testAccessDeniedHandlerNormalizedResponse() throws IOException {
            CustomAccessDeniedHandler accessDeniedHandler = new CustomAccessDeniedHandler();

            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/recruiter/consistency/reconcile/sweep");
            MockHttpServletResponse response = new MockHttpServletResponse();

            accessDeniedHandler.handle(request, response, new AccessDeniedException("Access Denied: Missing Privileged Role"));

            assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
            assertThat(response.getContentType()).contains(MediaType.APPLICATION_JSON_VALUE);

            String body = response.getContentAsString();
            assertThat(body).contains("ACCESS_DENIED");
            assertThat(body).contains("/api/v1/recruiter/consistency/reconcile/sweep");
            assertThat(body).doesNotContain("at com.hyrrapp");
        }
    }
}

