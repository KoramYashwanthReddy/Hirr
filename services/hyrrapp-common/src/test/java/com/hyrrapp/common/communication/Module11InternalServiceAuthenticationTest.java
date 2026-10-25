package com.hyrrapp.common.communication;

import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.config.CorrelationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 11: Enterprise Internal Service Authentication & Identity Isolation Tests")
class Module11InternalServiceAuthenticationTest {

    private static final String SECRET_KEY = "test-internal-secret-key-32-chars-length";
    private InternalServiceProperties properties;
    private ReplayNonceGuard replayNonceGuard;
    private InternalServiceAuthorizer authorizer;
    private InternalServiceSecurityFilter filter;

    @BeforeEach
    void setUp() {
        properties = new InternalServiceProperties();
        properties.setInternalServiceKey(SECRET_KEY);
        properties.setLocalServiceName("hyrrapp-billing-service");
        replayNonceGuard = new ReplayNonceGuard();
        authorizer = new InternalServiceAuthorizer();
        filter = new InternalServiceSecurityFilter(properties, replayNonceGuard, authorizer);

        SecurityContextHolder.clearContext();
        InternalTenantContext.clear();
        DelegatedUserContext.clear();
        CorrelationContext.clear();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        InternalTenantContext.clear();
        DelegatedUserContext.clear();
        CorrelationContext.clear();
    }

    @Test
    @DisplayName("AC-04 / AC-05: Valid HMAC signature establishes authenticated service principal and service-specific roles")
    void testValidHmacAuthenticationAndAuthorityAssignment() throws Exception {
        long now = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String caller = "hyrrapp-gateway";
        String path = "/internal/billing/entitlements/101";

        String signature = InternalHmacSigner.sign(caller, now, "GET", path, nonce, SECRET_KEY);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, caller);
        request.addHeader(InternalTenantContext.HEADER_TENANT_ID, "101");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                assertThat(auth).isNotNull();
                assertThat(auth.isAuthenticated()).isTrue();
                assertThat(auth.getPrincipal()).isEqualTo("hyrrapp-gateway");
                assertThat(auth).isInstanceOf(InternalServiceAuthenticationToken.class);

                List<String> authorities = auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .toList();

                assertThat(authorities).contains("ROLE_INTERNAL_SERVICE", "ROLE_SERVICE_HYRRAPP_GATEWAY");
            }
        };

        filter.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("AC-06: Unknown or unapproved caller service is rejected even with valid key")
    void testUnknownCallerServiceRejectedEvenWithValidKey() throws Exception {
        long now = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String unknownCaller = "untrusted-rogue-service";
        String path = "/internal/billing/entitlements/101";

        String signature = InternalHmacSigner.sign(unknownCaller, now, "GET", path, nonce, SECRET_KEY);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, unknownCaller);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Unauthorized or unrecognized internal service caller");
    }

    @Test
    @DisplayName("AC-05: Missing credentials are unconditionally rejected with 403 Forbidden")
    void testMissingCredentialsRejected() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/billing/entitlements/101");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Missing or invalid internal service credentials");
    }

    @Test
    @DisplayName("AC-04: Expired HMAC request signature (> 5 minutes clock skew) is rejected")
    void testExpiredHmacSignatureRejected() throws Exception {
        long expiredTime = System.currentTimeMillis() - 360_000L; // 6 minutes ago
        String caller = "hirrapp-monolith";
        String path = "/internal/billing/entitlements/101";

        String signature = InternalHmacSigner.sign(caller, expiredTime, "GET", path, SECRET_KEY);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(expiredTime));
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, caller);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Invalid or expired internal HMAC signature");
    }

    @Test
    @DisplayName("AC-04: Replay attack with duplicate nonce within time window is detected and rejected")
    void testReplayAttackRejected() throws Exception {
        long now = System.currentTimeMillis();
        String nonce = "replay-nonce-" + UUID.randomUUID();
        String caller = "hyrrapp-gateway";
        String path = "/internal/billing/entitlements/101";

        String signature = InternalHmacSigner.sign(caller, now, "GET", path, nonce, SECRET_KEY);

        // First attempt succeeds
        MockHttpServletRequest request1 = new MockHttpServletRequest("GET", path);
        request1.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request1.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request1.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request1.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, caller);

        MockHttpServletResponse response1 = new MockHttpServletResponse();
        filter.doFilter(request1, response1, new MockFilterChain());
        assertThat(response1.getStatus()).isEqualTo(200);

        // Replay of identical request fails
        MockHttpServletRequest request2 = new MockHttpServletRequest("GET", path);
        request2.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request2.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request2.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request2.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, caller);

        MockHttpServletResponse response2 = new MockHttpServletResponse();
        filter.doFilter(request2, response2, new MockFilterChain());
        assertThat(response2.getStatus()).isEqualTo(403);
        assertThat(response2.getContentAsString()).contains("Replay attack detected");
    }

    @Test
    @DisplayName("AC-05: Fallback pre-shared key verifies in constant time for approved caller")
    void testFallbackPresharedKeyAuthentication() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/billing/entitlements/202");
        request.addHeader(InternalTenantContext.HEADER_INTERNAL_KEY, SECRET_KEY);
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-monolith");

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("AC-08 / AC-09: Service identity is strictly separated from delegated end-user identity")
    void testSeparationOfServiceIdentityAndDelegatedUserIdentity() throws Exception {
        long now = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        String caller = "hyrrapp-gateway";
        String path = "/internal/billing/entitlements/505";

        String signature = InternalHmacSigner.sign(caller, now, "GET", path, nonce, SECRET_KEY);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, caller);
        request.addHeader(InternalTenantContext.HEADER_TENANT_ID, "505");

        // Forwarded End-User Identity Headers
        request.addHeader(DelegatedUserContext.HEADER_USER_ID, "99");
        request.addHeader(DelegatedUserContext.HEADER_AUTHENTICATED_USER, "sarah.architect@enterprise.org");
        request.addHeader(DelegatedUserContext.HEADER_USER_ROLES, "ROLE_RECRUITER,ROLE_COMPANY_ADMIN");

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                // 1. Service Workload Identity (Authenticated Principal)
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                assertThat(auth).isNotNull();
                assertThat(auth.getPrincipal()).isEqualTo("hyrrapp-gateway"); // Service identity, NOT user!
                assertThat(auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList())
                        .contains("ROLE_INTERNAL_SERVICE", "ROLE_SERVICE_HYRRAPP_GATEWAY")
                        .doesNotContain("ROLE_RECRUITER"); // User roles NOT mixed into service principal!

                // 2. Delegated End-User Subject Context
                DelegatedUserContext userCtx = DelegatedUserContext.get();
                assertThat(userCtx).isNotNull();
                assertThat(userCtx.getUserId()).isEqualTo(99L);
                assertThat(userCtx.getUsername()).isEqualTo("sarah.architect@enterprise.org");
                assertThat(userCtx.getTenantId()).isEqualTo("505");
                assertThat(userCtx.getRoles()).containsExactly("ROLE_RECRUITER", "ROLE_COMPANY_ADMIN");

                // 3. Token reference to delegated context
                InternalServiceAuthenticationToken serviceToken = (InternalServiceAuthenticationToken) auth;
                assertThat(serviceToken.hasDelegatedUser()).isTrue();
                assertThat(serviceToken.getDelegatedUserContext().getUserId()).isEqualTo(99L);
            }
        };

        filter.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(200);

        // Post-execution cleanup
        assertThat(DelegatedUserContext.get()).isNull();
        assertThat(InternalTenantContext.getTenantId()).isNull();
    }

    @Test
    @DisplayName("AC-07: InternalServiceAuthorizer validates caller-to-receiver authorization matrix")
    void testServiceAuthorizerMatrixRules() {
        // Monolith -> Billing allowed
        assertThat(authorizer.isAuthorized("hirrapp-monolith", "hyrrapp-billing-service", "GET", "/internal/billing/entitlements/101"))
                .isTrue();

        // Billing -> Notification dispatch allowed
        assertThat(authorizer.isAuthorized("hyrrapp-billing-service", "hyrrapp-notification-service", "POST", "/internal/notifications/dispatch"))
                .isTrue();

        // Gateway -> any internal route allowed
        assertThat(authorizer.isAuthorized("hyrrapp-gateway", "any-service", "POST", "/internal/jobs/create"))
                .isTrue();

        // Unauthorized caller path: hirrapp-jobs attempting to access non-entitlement billing route
        assertThat(authorizer.isAuthorized("hirrapp-jobs", "hyrrapp-billing-service", "DELETE", "/internal/billing/subscriptions/all"))
                .isFalse();

        // Unknown caller denied
        assertThat(authorizer.isAuthorized("unknown-caller", "hyrrapp-billing-service", "GET", "/internal/billing/entitlements/101"))
                .isFalse();
    }

    @Test
    @DisplayName("AC-07: Authenticated caller attempting unauthorized operation is rejected with 403")
    void testAuthenticatedCallerUnauthorizedOperationRejected() throws Exception {
        long now = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString();
        // hirrapp-jobs is only authorized for /internal/billing/entitlements/**
        String caller = "hirrapp-jobs";
        String unauthorizedPath = "/internal/billing/admin/reset";

        String signature = InternalHmacSigner.sign(caller, now, "POST", unauthorizedPath, nonce, SECRET_KEY);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", unauthorizedPath);
        request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request.addHeader(InternalHmacSigner.HEADER_NONCE, nonce);
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, caller);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("not authorized");
    }

    @Test
    @DisplayName("AC-04: Query parameter tampering alters HMAC signature and causes verification failure")
    void testQueryParameterTamperingFailsHmac() throws Exception {
        long now = System.currentTimeMillis();
        String caller = "hyrrapp-gateway";
        String originalPathWithQuery = "/internal/billing/entitlements/101?tier=BASIC";
        String tamperedPathWithQuery = "/internal/billing/entitlements/101?tier=ENTERPRISE";

        // Signature computed on original query param
        String signature = InternalHmacSigner.sign(caller, now, "GET", originalPathWithQuery, SECRET_KEY);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/billing/entitlements/101");
        request.setQueryString("tier=ENTERPRISE"); // Tampered query string
        request.addHeader(InternalHmacSigner.HEADER_SIGNATURE, signature);
        request.addHeader(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now));
        request.addHeader(InternalTenantContext.HEADER_CALLER_SERVICE, caller);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Invalid or expired internal HMAC signature");
    }

    @Test
    @DisplayName("AC-11: SensitiveDataRedactor masks service keys, passwords, and tokens from logs")
    void testSensitiveDataRedactorMasking() {
        String logMessage = "Request with internalServiceKey=my-super-secret-key-123456 and token=jwt.xyz.abc";
        String sanitized = SensitiveDataRedactor.redact(logMessage);

        assertThat(sanitized).doesNotContain("my-super-secret-key-123456");
        assertThat(sanitized).doesNotContain("jwt.xyz.abc");
        assertThat(sanitized).contains("[REDACTED]");
    }
}
