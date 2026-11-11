package com.hyrrapp.billing.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.billing.BillingServiceApplication;
import com.hyrrapp.billing.dto.CheckoutRequest;
import com.hyrrapp.billing.entity.CompanySubscription;
import com.hyrrapp.billing.service.BillingService;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = BillingServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("HirrApp Module 02: Razorpay Webhook Security & Ingestion Verification")
public class RazorpayWebhookSecurityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BillingService billingService;

    @Value("${hyrrapp.billing.webhook-secret:billing_webhook_signing_secret_dev_safe_2026}")
    private String webhookSecret;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private String calculateHmacSha256(byte[] data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to calculate HMAC-SHA256", e);
        }
    }

    private String createPaymentCapturedPayload(String eventId, String paymentId, Long companyId, String planCode,
                                               String orderId, int amountInr) throws Exception {
        Map<String, Object> payload = Map.of(
                "entity", "event",
                "account_id", "acc_test_123",
                "event", "payment.captured",
                "contains", java.util.List.of("payment"),
                "payload", Map.of(
                        "payment", Map.of(
                                "entity", Map.of(
                                        "id", paymentId,
                                        "entity", "payment",
                                        "amount", amountInr * 100,
                                        "currency", "INR",
                                        "status", "captured",
                                        "order_id", orderId,
                                        "notes", Map.of(
                                                "company_id", String.valueOf(companyId),
                                                "plan_code", planCode
                                        )
                                )
                        )
                ),
                "created_at", System.currentTimeMillis() / 1000L
        );
        return objectMapper.writeValueAsString(payload);
    }

    // =========================================================================
    // 1. SIGNATURE VALIDATION AND REJECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("Webhook missing X-Razorpay-Signature header is rejected with HTTP 400 Bad Request")
    void testMissingSignatureHeaderRejected() throws Exception {
        String payload = "{\"event\":\"payment.captured\"}";

        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Missing required X-Razorpay-Signature header"));
    }

    @Test
    @DisplayName("Webhook with blank X-Razorpay-Signature header is rejected with HTTP 400 Bad Request")
    void testBlankSignatureHeaderRejected() throws Exception {
        String payload = "{\"event\":\"payment.captured\"}";

        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Missing required X-Razorpay-Signature header"));
    }

    @Test
    @DisplayName("Webhook with non-hex signature format is rejected with HTTP 400 Bad Request")
    void testNonHexSignatureRejected() throws Exception {
        String payload = "{\"event\":\"payment.captured\"}";

        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", "not_a_valid_hex_signature_string_that_violates_64_hex_regex!!")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Invalid or malformed signature format"));
    }

    @Test
    @DisplayName("Webhook with invalid 64-hex character signature is rejected with HTTP 400 Bad Request")
    void testInvalidSignatureRejected() throws Exception {
        String payload = "{\"event\":\"payment.captured\"}";
        String invalid64Hex = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", invalid64Hex)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Invalid webhook signature"));
    }

    @Test
    @DisplayName("Webhook with tampered payload is rejected with HTTP 400 Bad Request")
    void testTamperedPayloadRejected() throws Exception {
        byte[] originalPayload = "{\"event\":\"payment.captured\",\"amount\":500}".getBytes(StandardCharsets.UTF_8);
        String validSig = calculateHmacSha256(originalPayload, webhookSecret);

        byte[] tamperedPayload = "{\"event\":\"payment.captured\",\"amount\":50000}".getBytes(StandardCharsets.UTF_8);

        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tamperedPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Invalid webhook signature"));
    }

    @Test
    @DisplayName("Webhook payload exceeding 256KB is rejected with HTTP 400 Bad Request")
    void testPayloadExceedingLimitRejected() throws Exception {
        byte[] oversized = new byte[262145]; // 256KB + 1 byte
        java.util.Arrays.fill(oversized, (byte) 'a');

        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(oversized))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Webhook payload exceeds 256KB limit"));
    }

    // =========================================================================
    // 2. SUCCESSFUL PROCESSING & IDEMPOTENCY TESTS
    // =========================================================================

    @Test
    @DisplayName("Valid signature payment.captured activates subscription successfully without JWT")
    void testValidWebhookProcessingSucceeds() throws Exception {
        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        String paymentId = "pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        Long companyId = 601L;

        CompanySubscription checkout = billingService.checkout(CheckoutRequest.builder().companyId(companyId).planCode("PREMIUM").build());
        String json = createPaymentCapturedPayload(eventId, paymentId, companyId, "PREMIUM", checkout.getProviderCheckoutSessionId(), 5);
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String signature = calculateHmacSha256(body, webhookSecret);

        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", signature)
                        .header("X-Razorpay-Event-Id", eventId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("processed"));
    }

    @Test
    @DisplayName("Duplicate webhook delivery is handled idempotently without re-processing")
    void testDuplicateWebhookDeliveryHandledIdempotently() throws Exception {
        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        String paymentId = "pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        Long companyId = 602L;

        CompanySubscription checkout = billingService.checkout(CheckoutRequest.builder().companyId(companyId).planCode("PRO").build());
        String json = createPaymentCapturedPayload(eventId, paymentId, companyId, "PRO", checkout.getProviderCheckoutSessionId(), 15);
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String signature = calculateHmacSha256(body, webhookSecret);

        // First delivery
        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", signature)
                        .header("X-Razorpay-Event-Id", eventId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("processed"));

        // Second delivery (duplicate replay)
        mockMvc.perform(post("/api/v1/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", signature)
                        .header("X-Razorpay-Event-Id", eventId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("duplicate"))
                .andExpect(jsonPath("$.data.message").value("Event already processed"));
    }

    @Test
    @DisplayName("Legacy /api/billing/webhook/razorpay route works identically without JWT")
    void testLegacyWebhookRouteWorksIdentically() throws Exception {
        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        String paymentId = "pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        Long companyId = 603L;

        CompanySubscription checkout = billingService.checkout(CheckoutRequest.builder().companyId(companyId).planCode("PREMIUM").build());
        String json = createPaymentCapturedPayload(eventId, paymentId, companyId, "PREMIUM", checkout.getProviderCheckoutSessionId(), 5);
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String signature = calculateHmacSha256(body, webhookSecret);

        mockMvc.perform(post("/api/billing/webhook/razorpay")
                        .header("X-Razorpay-Signature", signature)
                        .header("X-Razorpay-Event-Id", eventId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("processed"));
    }
}
