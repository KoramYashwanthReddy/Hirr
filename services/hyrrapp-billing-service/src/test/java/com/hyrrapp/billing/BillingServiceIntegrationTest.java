package com.hyrrapp.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.billing.dto.CheckoutRequest;
import com.hyrrapp.billing.dto.PaymentWebhookRequest;
import com.hyrrapp.billing.entity.CompanySubscription;
import com.hyrrapp.billing.entity.PaymentRecord;
import com.hyrrapp.billing.entity.SubscriptionPlan;
import com.hyrrapp.billing.repository.BillingInvoiceRepository;
import com.hyrrapp.billing.repository.CompanySubscriptionRepository;
import com.hyrrapp.billing.repository.PaymentRecordRepository;
import com.hyrrapp.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.billing.service.BillingService;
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
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = BillingServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("HirrApp Billing Service: Commercial Pricing Invariants, Subscriptions, and Idempotency Tests")
class BillingServiceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SubscriptionPlanRepository planRepository;

    @Autowired
    private CompanySubscriptionRepository subscriptionRepository;

    @Autowired
    private BillingInvoiceRepository invoiceRepository;

    @Autowired
    private PaymentRecordRepository paymentRepository;

    @Autowired
    private BillingService billingService;

    @Autowired
    private com.hyrrapp.billing.repository.SubscriptionLifecycleHistoryRepository historyRepository;

    @Autowired
    private com.hyrrapp.billing.repository.BillingOutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${hyrrapp.jwt.secret:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}")
    private String jwtSecret;

    @Value("${hyrrapp.services.internal-service-key:internal-service-secret-key-min-32-chars-long}")
    private String internalServiceKey;

    @Value("${hyrrapp.billing.webhook-secret:billing_webhook_signing_secret_dev_safe_2026}")
    private String webhookSecret;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        subscriptionRepository.deleteAll();
        historyRepository.deleteAll();
        outboxEventRepository.deleteAll();
        invoiceRepository.deleteAll();
        paymentRepository.deleteAll();
        InternalTenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    private String generateToken(Long companyId) {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        return Jwts.builder()
                .subject("tenant-user-" + companyId + "@hyrrapp.com")
                .claim("userId", companyId)
                .claim("role", "COMPANY_OWNER")
                .claim("companyId", companyId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000L))
                .signWith(Keys.hmacShaKeyFor(keyBytes))
                .compact();
    }

    @Test
    @DisplayName("Commercial Plan Invariants: Plans seeded with correct names, prices, limits, and quotas")
    void testCommercialPlansSeededInvariants() {
        List<SubscriptionPlan> plans = planRepository.findAll();
        assertThat(plans).hasSize(3);

        SubscriptionPlan free = planRepository.findByPlanCode("FREE").orElseThrow();
        assertThat(free.getName()).isEqualTo("Free Starter");
        assertThat(free.getPriceInr()).isEqualTo(1);
        assertThat(free.getJobPostingLimit()).isEqualTo(3);
        assertThat(free.isFeaturedAllowed()).isFalse();

        SubscriptionPlan premium = planRepository.findByPlanCode("PREMIUM").orElseThrow();
        assertThat(premium.getName()).isEqualTo("Premium Business");
        assertThat(premium.getPriceInr()).isEqualTo(5);
        assertThat(premium.getJobPostingLimit()).isEqualTo(15);
        assertThat(premium.isFeaturedAllowed()).isTrue();

        SubscriptionPlan pro = planRepository.findByPlanCode("PRO").orElseThrow();
        assertThat(pro.getName()).isEqualTo("Enterprise Pro");
        assertThat(pro.getPriceInr()).isEqualTo(15);
        assertThat(pro.getJobPostingLimit()).isEqualTo(100);
        assertThat(pro.isFeaturedAllowed()).isTrue();
    }

    @Test
    @DisplayName("Public API retrieves plan catalog successfully")
    void testPublicPlanCatalogEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/billing/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(3));
    }

    @Test
    @DisplayName("Checkout workflow creates PENDING subscription and preliminary invoice")
    void testCheckoutAndSubscriptionCreation() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .companyId(101L)
                .planCode("PREMIUM")
                .build();

        mockMvc.perform(post("/api/v1/billing/checkout")
                        .header("Authorization", "Bearer " + generateToken(101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(101))
                .andExpect(jsonPath("$.data.planCode").value("PREMIUM"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        assertThat(subscriptionRepository.findAll()).hasSize(1);
        assertThat(invoiceRepository.findAll()).hasSize(1);
        assertThat(invoiceRepository.findAll().get(0).getAmountInr()).isEqualTo(5);
    }

    @Test
    @DisplayName("Payment webhook enforces strict idempotency on repeated replays")
    void testPaymentWebhookIdempotency() throws Exception {
        billingService.checkout(CheckoutRequest.builder().companyId(202L).planCode("PRO").build());
        PaymentWebhookRequest request = PaymentWebhookRequest.builder()
                .transactionId("txn_order_999999")
                .companyId(202L)
                .amountInr(15)
                .gatewayProvider("RAZORPAY")
                .idempotencyKey("idem_key_uuid_777888999")
                .planCode("PRO")
                .build();

        long now = System.currentTimeMillis();
        String payloadToVerify = String.join("\n", request.getIdempotencyKey(), request.getTransactionId(),
                request.getCompanyId().toString(), request.getAmountInr().toString(), request.getGatewayProvider(), request.getPlanCode());
        String sig = InternalHmacSigner.sign(request.getGatewayProvider(), now, "POST", payloadToVerify, webhookSecret);

        // First attempt -> Success (Payment record created)
        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .header("X-Webhook-Signature", sig)
                        .header("X-Webhook-Timestamp", String.valueOf(now))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.idempotencyKey").value("idem_key_uuid_777888999"));

        assertThat(paymentRepository.findAll()).hasSize(1);
        assertThat(subscriptionRepository.findAll()).hasSize(1);

        // Replay attempt with same idempotency key -> Idempotent response, no duplicate records
        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .header("X-Webhook-Signature", sig)
                        .header("X-Webhook-Timestamp", String.valueOf(now))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.idempotencyKey").value("idem_key_uuid_777888999"));

        assertThat(paymentRepository.findAll()).hasSize(1);
        assertThat(subscriptionRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Payment webhook verifies cryptographic HMAC signature and rejects invalid tampering")
    void testWebhookCryptographicSignatureVerification() throws Exception {
        billingService.checkout(CheckoutRequest.builder().companyId(202L).planCode("PRO").build());
        PaymentWebhookRequest request = PaymentWebhookRequest.builder()
                .transactionId("txn_sig_verified_123")
                .companyId(202L)
                .amountInr(15)
                .gatewayProvider("RAZORPAY")
                .idempotencyKey("idem_sig_test_123")
                .planCode("PRO")
                .build();

        long now = System.currentTimeMillis();
        String payloadToVerify = String.join("\n", request.getIdempotencyKey(), request.getTransactionId(),
                request.getCompanyId().toString(), request.getAmountInr().toString(), request.getGatewayProvider(), request.getPlanCode());
        String validSig = InternalHmacSigner.sign("RAZORPAY", now, "POST", payloadToVerify, webhookSecret);

        // 1. Valid signature -> Accepted
        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .header("X-Webhook-Signature", validSig)
                        .header("X-Webhook-Timestamp", String.valueOf(now))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.transactionId").value("txn_sig_verified_123"));

        // 2. Tampered signature -> Rejected with 401 Unauthorized
        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .header("X-Webhook-Signature", "forged_invalid_signature_hex_code")
                        .header("X-Webhook-Timestamp", String.valueOf(now))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Service boundary enforces tenant isolation: cross-tenant subscription query blocked")
    void testCrossTenantSubscriptionIsolation() throws Exception {
        // Create active subscription for company 101
        CheckoutRequest request = CheckoutRequest.builder()
                .companyId(101L)
                .planCode("PRO")
                .build();
        mockMvc.perform(post("/api/v1/billing/checkout")
                        .header("Authorization", "Bearer " + generateToken(101L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        // Authenticated as tenant 202, querying tenant 101's subscription -> 403 Forbidden
        mockMvc.perform(get("/api/v1/billing/subscription")
                        .header("Authorization", "Bearer " + generateToken(202L))
                        .param("companyId", "101"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Access denied: Cross-tenant company access prohibited"));
    }

    @Test
    @DisplayName("Internal entitlements endpoint returns tenant features when authenticated with HMAC")
    void testInternalEntitlementsResolution() throws Exception {
        // Setup premium subscription for tenant 303
        CheckoutRequest request = CheckoutRequest.builder()
                .companyId(303L)
                .planCode("PREMIUM")
                .build();
        mockMvc.perform(post("/api/v1/billing/checkout")
                        .header("Authorization", "Bearer " + generateToken(303L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        billingService.processPaymentWebhook(PaymentWebhookRequest.builder()
                .transactionId("entitlement-payment-303")
                .companyId(303L)
                .amountInr(5)
                .gatewayProvider("RAZORPAY")
                .idempotencyKey("entitlement-idem-303")
                .planCode("PREMIUM")
                .build());

        long now = System.currentTimeMillis();
        String path = "/internal/billing/entitlements/303";
        String sig = InternalHmacSigner.sign("hirrapp-jobs", now, "GET", path, internalServiceKey);

        // Internal query with HMAC signature
        mockMvc.perform(get(path)
                        .header(InternalHmacSigner.HEADER_SIGNATURE, sig)
                        .header(InternalHmacSigner.HEADER_TIMESTAMP, String.valueOf(now))
                        .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activePlan").value("PREMIUM"))
                .andExpect(jsonPath("$.data.featuredAllowed").value(true))
                .andExpect(jsonPath("$.data.jobPostingLimit").value(15));
    }

    @Test
    @DisplayName("Internal entitlements endpoint rejects unauthorized access without key")
    void testInternalSecurityRejection() throws Exception {
        mockMvc.perform(get("/internal/billing/entitlements/303"))
                .andExpect(status().isForbidden());
    }
}
