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
import com.hyrrapp.common.communication.InternalHmacSigner;
import com.hyrrapp.common.communication.InternalServiceSecurityFilter;
import com.hyrrapp.common.communication.InternalTenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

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
    private InternalServiceSecurityFilter securityFilter;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(securityFilter)
                .build();
        subscriptionRepository.deleteAll();
        invoiceRepository.deleteAll();
        paymentRepository.deleteAll();
        InternalTenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    @Test
    @DisplayName("Preserves mandatory HirrApp commercial plan pricing: Free ₹1, Premium ₹5, Pro ₹15")
    void testCommercialPricingInvariants() {
        List<SubscriptionPlan> plans = planRepository.findAll();
        assertThat(plans).isNotEmpty();

        SubscriptionPlan freePlan = planRepository.findByPlanCode("FREE").orElseThrow();
        SubscriptionPlan premiumPlan = planRepository.findByPlanCode("PREMIUM").orElseThrow();
        SubscriptionPlan proPlan = planRepository.findByPlanCode("PRO").orElseThrow();

        assertThat(freePlan.getPriceInr()).isEqualTo(1);
        assertThat(premiumPlan.getPriceInr()).isEqualTo(5);
        assertThat(proPlan.getPriceInr()).isEqualTo(15);
    }

    @Test
    @DisplayName("Checkout initiates active subscription and generates invoice")
    void testCheckoutAndSubscriptionCreation() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .companyId(101L)
                .planCode("PREMIUM")
                .build();

        mockMvc.perform(post("/api/v1/billing/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(101))
                .andExpect(jsonPath("$.data.planCode").value("PREMIUM"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        assertThat(subscriptionRepository.findAll()).hasSize(1);
        assertThat(invoiceRepository.findAll()).hasSize(1);
        assertThat(invoiceRepository.findAll().get(0).getAmountInr()).isEqualTo(5);
    }

    @Test
    @DisplayName("Payment webhook enforces strict idempotency on repeated replays")
    void testPaymentWebhookIdempotency() throws Exception {
        PaymentWebhookRequest request = PaymentWebhookRequest.builder()
                .transactionId("txn_order_999999")
                .companyId(202L)
                .amountInr(15)
                .gatewayProvider("RAZORPAY")
                .idempotencyKey("idem_key_uuid_777888999")
                .planCode("PRO")
                .build();

        // First attempt -> Success (Payment record created)
        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.idempotencyKey").value("idem_key_uuid_777888999"));

        assertThat(paymentRepository.findAll()).hasSize(1);
        assertThat(subscriptionRepository.findAll()).hasSize(1);

        // Second attempt (exact same idempotency key replay) -> Returns existing record without duplicate
        mockMvc.perform(post("/api/v1/billing/webhook/payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.idempotencyKey").value("idem_key_uuid_777888999"));

        // Invariant: Count MUST still be 1 (no duplicate charge or duplicate payment record)
        assertThat(paymentRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Payment webhook with cryptographic HMAC signature verifies successfully")
    void testPaymentWebhookSignatureVerification() throws Exception {
        String webhookSecret = "billing_webhook_signing_secret_dev_safe_2026";
        long now = System.currentTimeMillis();

        PaymentWebhookRequest request = PaymentWebhookRequest.builder()
                .transactionId("txn_sig_verified_123")
                .companyId(404L)
                .amountInr(5)
                .gatewayProvider("STRIPE")
                .idempotencyKey("idem_sig_key_444")
                .planCode("PREMIUM")
                .build();

        String payloadToSign = request.getIdempotencyKey() + ":" + request.getTransactionId() + ":" + request.getAmountInr();
        String validSig = InternalHmacSigner.sign(request.getGatewayProvider(), now, "POST", payloadToSign, webhookSecret);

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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        // Authenticated as tenant 202, querying tenant 101's subscription -> 403 Forbidden
        InternalTenantContext.setTenantId(202L);

        mockMvc.perform(get("/api/v1/billing/subscription")
                        .param("companyId", "101"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Cross-tenant subscription access prohibited"));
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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        long now = System.currentTimeMillis();
        String secret = "internal-service-secret-key-min-32-chars-long";
        String sig = InternalHmacSigner.sign("hirrapp-jobs", now, "GET", "/internal/billing/entitlements/303", secret);

        // Internal query with HMAC signature
        mockMvc.perform(get("/internal/billing/entitlements/303")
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
