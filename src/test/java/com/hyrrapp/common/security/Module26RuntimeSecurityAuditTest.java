package com.hyrrapp.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.communication.InternalHmacSigner;
import com.hyrrapp.common.communication.ReplayNonceGuard;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import com.hyrrapp.common.tenant.TenantSecurityAuditLogger;
import com.hyrrapp.gateway.GatewayHeaderSanitizationFilter;
import com.hyrrapp.gateway.GatewayProperties;
import com.hyrrapp.gateway.SanitizedHeaderHttpServletRequestWrapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.security.protection.SensitiveDataRedactor;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.URI;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Enterprise automated verification for Module 26:
 * Runtime Security & Threat Verification.
 *
 * CRITICAL SAFETY INVARIANT:
 * All tests execute in-memory with isolated mocks and unit instrumentation.
 * PostgreSQL port 5432 is strictly protected and NEVER contacted.
 */
@DisplayName("Module 26 — Runtime Security & Threat Verification Test Suite")
class Module26RuntimeSecurityAuditTest {

    private static final String VALID_TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351";
    private static final String INTERNAL_HMAC_SECRET = "hyrr-internal-hmac-shared-key-test-minimum-256-bits-entropy-guaranteed";

    // =========================================================================
    // Test Group A: Authentication & JWT Verification
    // =========================================================================
    @Nested
    @DisplayName("Group A — Authentication & JWT Verification")
    class GroupA_AuthenticationAndJwtVerification {

        private JwtTokenProvider jwtTokenProvider;

        @BeforeEach
        void setUp() {
            jwtTokenProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", VALID_TEST_SECRET);
            ReflectionTestUtils.setField(jwtTokenProvider, "expirationMs", 3600000L);
            jwtTokenProvider.init();
        }

        @Test
        @DisplayName("A1: Valid token is generated and verified with correct subject and claims")
        void testValidJwtTokenVerification() {
            User user = new User();
            user.setId(101L);
            user.setEmail("candidate@example.com");
            user.setFirstName("John");
            user.setLastName("Candidate");
            user.setRole(Role.USER);

            UserPrincipal principal = UserPrincipal.create(user);
            String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

            assertThat(token).isNotBlank();
            assertThat(jwtTokenProvider.validateToken(token)).isTrue();
            assertThat(jwtTokenProvider.getUsernameFromToken(token)).isEqualTo("candidate@example.com");
        }

        @Test
        @DisplayName("A2: Null, empty, and blank tokens are safely rejected without throwing unhandled exceptions")
        void testEmptyOrBlankTokenRejection() {
            assertThat(jwtTokenProvider.validateToken(null)).isFalse();
            assertThat(jwtTokenProvider.validateToken("")).isFalse();
            assertThat(jwtTokenProvider.validateToken("   ")).isFalse();

            assertThatThrownBy(() -> jwtTokenProvider.getUsernameFromToken(null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> jwtTokenProvider.getUsernameFromToken(" "))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("A3: Tampered signature or modified payload is strictly rejected")
        void testTamperedJwtRejection() {
            User user = new User();
            user.setId(102L);
            user.setEmail("tamper@example.com");
            user.setRole(Role.USER);

            UserPrincipal principal = UserPrincipal.create(user);
            String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

            String tampered = token.substring(0, token.length() - 4) + "ZZZZ";
            assertThat(jwtTokenProvider.validateToken(tampered)).isFalse();
        }

        @Test
        @DisplayName("A4: Unsigned token or algorithm confusion ('none') is strictly rejected")
        void testAlgorithmConfusionNoneRejected() {
            // Header {"alg":"none","typ":"JWT"} -> eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0
            // Payload {"sub":"admin@example.com","role":"ADMIN"} -> eyJzdWIiOiJhZG1pbkBleGFtcGxlLmNvbSIsInJvbGUiOiJBRE1JTiJ9
            String unsignedToken = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiJhZG1pbkBleGFtcGxlLmNvbSIsInJvbGUiOiJBRE1JTiJ9.";
            assertThat(jwtTokenProvider.validateToken(unsignedToken)).isFalse();
        }

        @Test
        @DisplayName("A5: Expired tokens fail validation")
        void testExpiredTokenValidation() {
            JwtTokenProvider shortLived = new JwtTokenProvider();
            ReflectionTestUtils.setField(shortLived, "jwtSecret", VALID_TEST_SECRET);
            ReflectionTestUtils.setField(shortLived, "expirationMs", -5000L); // Already expired
            shortLived.init();

            User user = new User();
            user.setId(103L);
            user.setEmail("expired@example.com");
            user.setRole(Role.USER);

            UserPrincipal principal = UserPrincipal.create(user);
            String expiredToken = shortLived.generateTokenFromUserDetails(principal);

            assertThat(shortLived.validateToken(expiredToken)).isFalse();
        }

        @Test
        @DisplayName("A6: Weak signing secrets (< 256 bits) are strictly rejected during initialization")
        void testWeakSecretRejectedAtStartup() {
            JwtTokenProvider weakKeyProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(weakKeyProvider, "jwtSecret", "short-weak-key");

            assertThatThrownBy(weakKeyProvider::init)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("at least 256 bits");
        }
    }

    // =========================================================================
    // Test Group B: Gateway Header Sanitization & Spoofing Defense
    // =========================================================================
    @Nested
    @DisplayName("Group B — Gateway Header Sanitization & Spoofing Defense")
    class GroupB_GatewayHeaderSanitization {

        @Test
        @DisplayName("B1: Ingress requests attempting to forge internal identity or role headers are stripped")
        void testForgedInternalHeadersStripped() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("X-Internal-Service-Key", "forged-secret-key");
            request.addHeader("X-Tenant-ID", "999");
            request.addHeader("X-Caller-Service", "evil-service");
            request.addHeader("X-User-Roles", "ROLE_SUPER_ADMIN");
            request.addHeader("X-Forwarded-User", "admin@hyrrapp.internal");
            request.addHeader("Authorization", "Bearer legitimate-token");
            request.addHeader("Content-Type", "application/json");

            SanitizedHeaderHttpServletRequestWrapper wrapper = new SanitizedHeaderHttpServletRequestWrapper(request);

            // Forged internal headers must return null
            assertThat(wrapper.getHeader("X-Internal-Service-Key")).isNull();
            assertThat(wrapper.getHeader("X-Tenant-ID")).isNull();
            assertThat(wrapper.getHeader("X-Caller-Service")).isNull();
            assertThat(wrapper.getHeader("X-User-Roles")).isNull();
            assertThat(wrapper.getHeader("X-Forwarded-User")).isNull();

            // Legitimate headers must be preserved intact
            assertThat(wrapper.getHeader("Authorization")).isEqualTo("Bearer legitimate-token");
            assertThat(wrapper.getHeader("Content-Type")).isEqualTo("application/json");

            // Header name enumeration must exclude all untrusted headers
            List<String> names = Collections.list(wrapper.getHeaderNames());
            assertThat(names).contains("Authorization", "Content-Type");
            assertThat(names).doesNotContain("X-Internal-Service-Key", "X-Tenant-ID", "X-Caller-Service", "X-User-Roles");
        }

        @Test
        @DisplayName("B2: Header values containing CRLF injection control characters are sanitized")
        void testCrlfHeaderInjectionSanitized() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("X-Custom-Tracking", "test-val\r\nSet-Cookie: sessionId=malicious");

            SanitizedHeaderHttpServletRequestWrapper wrapper = new SanitizedHeaderHttpServletRequestWrapper(request);
            String sanitized = wrapper.getHeader("X-Custom-Tracking");

            assertThat(sanitized).doesNotContain("\r");
            assertThat(sanitized).doesNotContain("\n");
            assertThat(sanitized).isEqualTo("test-valSet-Cookie: sessionId=malicious");
        }

        @Test
        @DisplayName("B3: Direct external ingress to internal service endpoints (/internal/**) is blocked with 403 Forbidden")
        void testDirectInternalAccessBlocked() throws Exception {
            GatewayProperties props = new GatewayProperties();
            props.setEnabled(true);
            props.setBlockDirectInternalAccess(true);

            ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
            GatewayHeaderSanitizationFilter filter = new GatewayHeaderSanitizationFilter(props, mapper);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/jobs/all");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(request, response, chain);

            assertThat(response.getStatus()).isEqualTo(403);
            assertThat(response.getContentAsString()).contains("FORBIDDEN_INTERNAL_ROUTE");
        }
    }

    // =========================================================================
    // Test Group C: Internal Service HMAC Authentication & Anti-Replay
    // =========================================================================
    @Nested
    @DisplayName("Group C — Internal Service HMAC Authentication & Anti-Replay")
    class GroupC_InternalHmacAndAntiReplay {

        @Test
        @DisplayName("C1: Valid HMAC signature matches caller, method, path, and timestamp")
        void testValidHmacSignatureVerification() {
            long now = System.currentTimeMillis();
            String caller = "job-service";
            String method = "GET";
            String path = "/internal/v1/companies/1001";
            String nonce = "nonce-uuid-1234";

            String signature = InternalHmacSigner.sign(caller, now, method, path, nonce, INTERNAL_HMAC_SECRET);
            assertThat(signature).isNotBlank();

            boolean valid = InternalHmacSigner.verify(
                    signature, String.valueOf(now), caller, method, path, nonce, INTERNAL_HMAC_SECRET);
            assertThat(valid).isTrue();
        }

        @Test
        @DisplayName("C2: Tampered path or modified method fails HMAC verification")
        void testTamperedHmacFailsVerification() {
            long now = System.currentTimeMillis();
            String caller = "job-service";
            String method = "GET";
            String path = "/internal/v1/companies/1001";
            String nonce = "nonce-uuid-1234";

            String signature = InternalHmacSigner.sign(caller, now, method, path, nonce, INTERNAL_HMAC_SECRET);

            // Attacker modifies path to target company 9999
            boolean valid = InternalHmacSigner.verify(
                    signature, String.valueOf(now), caller, method, "/internal/v1/companies/9999", nonce, INTERNAL_HMAC_SECRET);
            assertThat(valid).isFalse();
        }

        @Test
        @DisplayName("C3: Replayed nonce within replay window is detected and rejected by ReplayNonceGuard")
        void testReplayNonceGuardRejection() {
            ReplayNonceGuard guard = new ReplayNonceGuard(300_000L);
            long now = System.currentTimeMillis();
            String nonce = "unique-transaction-nonce-001";

            // First execution is accepted
            boolean firstCall = guard.recordAndValidate("application-service", nonce, now);
            assertThat(firstCall).isTrue();

            // Replay with identical nonce is strictly rejected
            boolean replayedCall = guard.recordAndValidate("application-service", nonce, now);
            assertThat(replayedCall).isFalse();
        }

        @Test
        @DisplayName("C4: Stale timestamp outside the 5-minute skew window is rejected")
        void testStaleTimestampReplayWindow() {
            ReplayNonceGuard guard = new ReplayNonceGuard(300_000L);
            long staleTimestamp = System.currentTimeMillis() - 400_000L; // 6.6 minutes old

            boolean accepted = guard.recordAndValidate("job-service", "nonce-stale-01", staleTimestamp);
            assertThat(accepted).isFalse();
        }
    }

    // =========================================================================
    // Test Group D: Multi-Tenant Isolation & Object-Level Authorization
    // =========================================================================
    @Nested
    @DisplayName("Group D — Multi-Tenant Isolation & Object-Level Authorization")
    class GroupD_MultiTenantIsolation {

        private TenantDataIsolationGuard isolationGuard;

        @BeforeEach
        void setUp() {
            TenantSecurityAuditLogger auditLogger = mock(TenantSecurityAuditLogger.class);
            isolationGuard = new TenantDataIsolationGuard(auditLogger);
            TenantContextHolder.clear();
        }

        @AfterEach
        void tearDown() {
            TenantContextHolder.clear();
        }

        @Test
        @DisplayName("D1: Matching tenant context successfully accesses tenant-owned resource")
        void testMatchingTenantAccessAllowed() {
            TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                    .tenantId(42L)
                    .tenantName("Acme Recruiting")
                    .userEmail("recruiter@acme.com")
                    .globalAdmin(false)
                    .tenantRole(CompanyRole.RECRUITER)
                    .build();
            TenantContextHolder.setContext(descriptor);

            // Resource belongs to Company 42 -> allowed without throwing
            isolationGuard.assertBelongsToTenant(42L, "JobPosting", 1001L);
        }

        @Test
        @DisplayName("D2: Cross-tenant access throws ResourceNotFoundException (preventing ID enumeration)")
        void testCrossTenantAccessThrowsNotFound() {
            TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                    .tenantId(42L)
                    .tenantName("Acme Recruiting")
                    .userEmail("recruiter@acme.com")
                    .globalAdmin(false)
                    .tenantRole(CompanyRole.RECRUITER)
                    .build();
            TenantContextHolder.setContext(descriptor);

            // User from Company 42 tries to access resource belonging to Company 99
            assertThatThrownBy(() -> isolationGuard.assertBelongsToTenant(99L, "JobApplication", 5005L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("JobApplication");
        }

        @Test
        @DisplayName("D3: Platform Global Admin has authorized cross-tenant inspection capability")
        void testGlobalAdminPermittedCrossTenant() {
            TenantContextDescriptor adminDescriptor = TenantContextDescriptor.builder()
                    .tenantId(null)
                    .tenantName("SuperAdmin")
                    .userEmail("superadmin@hyrrapp.internal")
                    .globalAdmin(true)
                    .build();
            TenantContextHolder.setContext(adminDescriptor);

            // Global admin can inspect resources of any tenant
            isolationGuard.assertBelongsToTenant(1L, "Subscription", 88L);
            isolationGuard.assertBelongsToTenant(99L, "Subscription", 99L);
        }

        @Test
        @DisplayName("D4: Missing tenant context throws UnauthorizedException when required")
        void testMissingTenantContextThrowsUnauthorized() {
            assertThatThrownBy(TenantContextHolder::getRequiredTenantId)
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("verified tenant context is required");
        }
    }

    // =========================================================================
    // Test Group E: Sensitive Data Redaction & Diagnostics Leakage Defense
    // =========================================================================
    @Nested
    @DisplayName("Group E — Sensitive Data Redaction & Diagnostics Leakage Defense")
    class GroupE_SensitiveDataRedactionAndSsrf {

        private final SensitiveDataRedactor redactor = new SensitiveDataRedactor();
        private final OutboundNetworkSecurityService ssrfGuard = new OutboundNetworkSecurityService();

        @Test
        @DisplayName("E1: Redactor masks passwords, tokens, API keys, and connection strings from unstructured text")
        void testUnstructuredTextRedaction() {
            String text = "User login failed for password=\"SecretPass123!\" with token: eyJhbGciOiJIUzI1NiJ9.test and postgres://admin:supersecret@db.internal:5432/hyrrapp";
            String redacted = redactor.redact(text);

            assertThat(redacted).doesNotContain("SecretPass123!");
            assertThat(redacted).doesNotContain("supersecret");
            assertThat(redacted).contains("[REDACTED]");
        }

        @Test
        @DisplayName("E2: Redactor masks sensitive fields in structured JSON payloads")
        void testJsonPayloadRedaction() {
            String json = "{\"username\":\"john@example.com\",\"password\":\"ClearTextPassword\",\"apiKey\":\"sk_live_12345\"}";
            String redacted = redactor.redactJson(json);

            assertThat(redacted).doesNotContain("ClearTextPassword");
            assertThat(redacted).doesNotContain("sk_live_12345");
            assertThat(redacted).contains("[REDACTED]");
        }

        @Test
        @DisplayName("E3: SSRF protection blocks loopback (127.0.0.1) and AWS cloud metadata (169.254.169.254)")
        void testSsrfBlocksLoopbackAndCloudMetadata() {
            URI loopback = URI.create("http://127.0.0.1:8080/internal/metrics");
            URI metadata = URI.create("http://169.254.169.254/latest/meta-data/");

            assertThatThrownBy(() -> ssrfGuard.validateDestination(loopback, null, "webhook"))
                    .isInstanceOf(BusinessException.class);

            assertThatThrownBy(() -> ssrfGuard.validateDestination(metadata, null, "calendar"))
                    .isInstanceOf(BusinessException.class);
        }

        @Test
        @DisplayName("E4: SSRF protection rejects user credentials in URL and disallowed ports")
        void testSsrfRejectsCredentialsAndDisallowedPorts() {
            URI credentialUri = URI.create("https://admin:secret@api.external.com/webhook");
            URI sshPortUri = URI.create("https://api.external.com:22/webhook");

            assertThatThrownBy(() -> ssrfGuard.validateDestination(credentialUri, null, "webhook"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("user credentials");

            assertThatThrownBy(() -> ssrfGuard.validateDestination(sshPortUri, null, "webhook"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("port 22");
        }
    }
}
