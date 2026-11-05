package com.hyrrapp.billing.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.billing.BillingServiceApplication;
import com.hyrrapp.billing.dto.CheckoutRequest;
import com.hyrrapp.billing.dto.PaymentWebhookRequest;
import com.hyrrapp.common.communication.InternalHmacSigner;
import com.hyrrapp.common.communication.InternalTenantContext;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = BillingServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("HirrApp Module 01: Billing Security Foundation & Threat Remediation Tests")
public class BillingSecurityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private BillingJwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${hyrrapp.jwt.secret:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}")
    private String jwtSecret;

    @Value("${hyrrapp.services.internal-service-key:internal-service-secret-key-min-32-chars-long}")
    private String internalServiceKey;

    @Value("${hyrrapp.billing.webhook-secret:billing_webhook_signing_secret_dev_safe_2026}")
    private String webhookSecret;

    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        InternalTenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    // =========================================================================
    // 1. JWT TOKEN PROVIDER VALIDATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Valid JWT token parses subject, role, and companyId correctly")
    void testValidJwtTokenParsing() {
        String token = generateTestToken(101L, "user@hyrrapp.com", "COMPANY_OWNER", 501L, 3600_000L);
        assertThat(tokenProvider.validateToken(token)).isTrue();
        assertThat(tokenProvider.getUserId(token)).isEqualTo(101L);
        assertThat(tokenProvider.getEmail(token)).isEqualTo("user@hyrrapp.com");
        assertThat(tokenProvider.getRole(token)).isEqualTo("COMPANY_OWNER");
        assertThat(tokenProvider.getCompanyId(token)).isEqualTo(501L);
    }

    @Test
    @DisplayName("Expired JWT token is rejected")
    void testExpiredJwtTokenRejected() {
        String expiredToken = generateTestToken(101L, "user@hyrrapp.com", "USER", 501L, -3600_000L);
        assertThat(tokenProvider.validateToken(expiredToken)).isFalse();
    }

    @Test
    @DisplayName("Tampered JWT token signature is rejected")
    void testTamperedTokenRejected() {
        String validToken = generateTestToken(101L, "user@hyrrapp.com", "USER", 501L, 3600_000L);
        String tamperedToken = validToken.substring(0, validToken.length() - 5) + "abcde";
        assertThat(tokenProvider.validateToken(tamperedToken)).isFalse();
    }

    // =========================================================================
    // 2. AUTHENTICATION ENFORCEMENT & PUBLIC ROUTE TESTS
    // =========================================================================

    @Test
    @DisplayName("Unauthenticated request to subscription lifecycle is rejected with HTTP 401")
    void testUnauthenticatedSubscriptionAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/billing/subscription")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Unauthenticated checkout attempt is rejected with HTTP 401")
    void testUnauthenticatedCheckoutRejected() throws Exception {
        CheckoutRequest req = CheckoutRequest.builder()
                .companyId(501L)
                .planCode("PREMIUM")
                .build();

        mockMvc.perform(post("/api/v1/billing/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Public commercial plans endpoint is accessible without authentication")
    void testPublicPlansEndpointAccessible() throws Exception {
        mockMvc.perform(get("/api/v1/billing/plans")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("Public Actuator health endpoint is accessible without authentication")
    void testActuatorHealthAccessible() throws Exception {
        mockMvc.perform(get("/actuator/health")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // 3. CRYPTOGRAPHIC WEBHOOK SECURITY TESTS
    // =========================================================================

    @Test
    @DisplayName("Payment webhook missing signature header is rejected with HTTP 401")
    void testWebhookMissingSignatureRejected() throws Exception {
        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .transactionId("tx_test_123")
                .companyId(501L)
                .gatewayProvider("RAZORPAY")
                .idempotencyKey("idem_123")
                .amountInr(5000)
                .planCode("PREMIUM")
                .build();

        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Payment webhook with invalid cryptographic signature is rejected with HTTP 401")
    void testWebhookInvalidSignatureRejected() throws Exception {
        PaymentWebhookRequest req = PaymentWebhookRequest.builder()
                .transactionId("tx_test_123")
                .companyId(501L)
                .gatewayProvider("RAZORPAY")
                .idempotencyKey("idem_123")
                .amountInr(5000)
                .planCode("PREMIUM")
                .build();

        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .header("X-Webhook-Signature", "invalid_signature_hex_12345")
                        .header("X-Webhook-Timestamp", String.valueOf(System.currentTimeMillis()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    // =========================================================================
    // 4. TENANT ISOLATION & IDOR ATTACK DEFENSE TESTS
    // =========================================================================

    @Test
    @DisplayName("User without verified company context is rejected with HTTP 403 (Fail-Closed)")
    void testMissingTenantContextFailsClosed() throws Exception {
        // Token has no companyId
        String userToken = generateTestToken(202L, "solo_user@hyrrapp.com", "USER", null, 3600_000L);

        mockMvc.perform(get("/api/v1/billing/subscription")
                        .header("Authorization", "Bearer " + userToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("Cross-tenant access attempt (IDOR) is blocked with HTTP 403")
    void testCrossTenantIdorAttemptBlocked() throws Exception {
        // Authenticated user belongs to company 501, but passes query param companyId=999
        String userToken = generateTestToken(101L, "owner@company501.com", "COMPANY_OWNER", 501L, 3600_000L);

        mockMvc.perform(get("/api/v1/billing/subscription")
                        .header("Authorization", "Bearer " + userToken)
                        .param("companyId", "999")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("Authorized company owner can access their own verified company subscription")
    void testAuthorizedCompanyAccessAllowed() throws Exception {
        String userToken = generateTestToken(101L, "owner@company501.com", "COMPANY_OWNER", 501L, 3600_000L);

        // Accessing company 501 with token for company 501: Passes tenant isolation check
        mockMvc.perform(get("/api/v1/billing/subscription")
                        .header("Authorization", "Bearer " + userToken)
                        .param("companyId", "501")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound()); // NotFound because no subscription exists yet, but 403 was avoided!
    }

    @Test
    @DisplayName("Platform administrator (SUPER_ADMIN) can inspect any company billing")
    void testSuperAdminCanInspectAnyCompany() throws Exception {
        String adminToken = generateTestToken(1L, "admin@hyrrapp.com", "SUPER_ADMIN", null, 3600_000L);

        mockMvc.perform(get("/api/v1/billing/subscription")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("companyId", "999")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound()); // Authorized to query company 999
    }

    // =========================================================================
    // 5. INTERNAL SERVICE ENDPOINT PROTECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("Internal entitlements endpoint rejects unauthenticated access")
    void testInternalEntitlementsWithoutAuthRejected() throws Exception {
        mockMvc.perform(get("/internal/billing/entitlements/501"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Internal entitlements endpoint accepts valid HMAC signed request")
    void testInternalEntitlementsWithValidHmacAccepted() throws Exception {
        long now = System.currentTimeMillis();
        String path = "/internal/billing/entitlements/501";
        String sig = InternalHmacSigner.sign("hirrapp-jobs", now, "GET", path, internalServiceKey);

        mockMvc.perform(get(path)
                        .header(InternalHmacSigner.HEADER_SIGNATURE, sig)
                        .header(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now))
                        .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activePlan").value("FREE"));
    }

    private String generateTestToken(Long userId, String email, String role, Long companyId, long expiryOffsetMs) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expiryOffsetMs);

        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("role", role)
                .issuedAt(now)
                .expiration(expiry);

        if (companyId != null) {
            builder.claim("companyId", companyId);
        }

        return builder.signWith(signingKey).compact();
    }
}
