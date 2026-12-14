package com.hyrrapp.modules.billing.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("HirrApp Module 04: Razorpay Production Provider Integration Tests")
class RazorpayProductionIntegrationTest {

    @Mock
    private BillingSettingRepository settingRepository;

    private RazorpayHelperService razorpayHelper;
    private RazorpayApiClient apiClient;
    private RazorpayPaymentProviderAdapter adapter;

    private static final String KEY_ID = "rzp_test_51AbCdEfGhIjKl";
    private static final String KEY_SECRET = "SecRetKey1234567890abcdef12";

    @BeforeEach
    void setUp() {
        razorpayHelper = new RazorpayHelperService();
        apiClient = new RazorpayApiClient(new ObjectMapper());
        apiClient.setExplicitMockMode(true);
        adapter = new RazorpayPaymentProviderAdapter(razorpayHelper, settingRepository, apiClient);

        when(settingRepository.findBySettingKey("razorpay_key_id"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_key_id").settingValue(KEY_ID).build()));
        when(settingRepository.findBySettingKey("razorpay_key_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_key_secret").settingValue(KEY_SECRET).build()));
        when(settingRepository.findBySettingKey("razorpay_enabled"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_enabled").settingValue("true").build()));
    }

    @Nested
    @DisplayName("1. Order Creation & Provider Response")
    class OrderCreationTests {

        @Test
        @DisplayName("1.1 PaymentOrderRequest creates real order structure and checkout key")
        void testCreatePaymentOrder() {
            PaymentOrderRequest req = PaymentOrderRequest.builder()
                    .amount(BigDecimal.valueOf(500))
                    .currency("INR")
                    .planCode("PREMIUM")
                    .transactionNo("TXN-TEST-1001")
                    .idempotencyKey("idem-test-1001")
                    .build();

            PaymentOrderResult result = adapter.createPaymentOrder(req);

            assertNotNull(result);
            assertEquals(PaymentProviderType.RAZORPAY, result.getProvider());
            assertThat(result.getProviderOrderId()).startsWith("order_");
            assertEquals(KEY_ID, result.getCheckoutKeyId());
            assertEquals(PaymentNormalizedStatus.ORDER_PENDING, result.getStatus());
            assertEquals("INR", result.getCurrency());
            assertEquals(BigDecimal.valueOf(500), result.getAmount());
            assertNotNull(result.getRawResponse());
        }
    }

    @Nested
    @DisplayName("2. Signature Verification & Zero Bypass Defense")
    class SignatureVerificationTests {

        @Test
        @DisplayName("2.1 Legitimate HMAC-SHA256 signature is accepted")
        void testLegitimateSignatureAccepted() throws Exception {
            String orderId = "order_O4Test00000001";
            String paymentId = "pay_P4Test00000001";
            String signature = razorpayHelper.calculateHmacSha256(orderId + "|" + paymentId, KEY_SECRET);

            assertTrue(adapter.verifyPaymentSignature(orderId, paymentId, signature),
                    "Cryptographically valid Razorpay signature must be accepted");
        }

        @Test
        @DisplayName("2.2 Fake/Simulated signature (sig_sim_...) is strictly rejected without bypass")
        void testSimulatedSignatureRejected() {
            String orderId = "order_O4Test00000002";
            String paymentId = "pay_sim_123456789";
            String fakeSig = "sig_sim_123456789";

            assertFalse(adapter.verifyPaymentSignature(orderId, paymentId, fakeSig),
                    "FAIL-CLOSED: Fake signature format (sig_sim_...) must be rejected");
        }

        @Test
        @DisplayName("2.3 Wrong key secret fails signature verification")
        void testWrongKeySecretRejects() throws Exception {
            String orderId = "order_O4Test00000003";
            String paymentId = "pay_P4Test00000003";
            String signature = razorpayHelper.calculateHmacSha256(orderId + "|" + paymentId, "different_secret_key");

            assertFalse(adapter.verifyPaymentSignature(orderId, paymentId, signature),
                    "Signature generated with wrong secret must be rejected");
        }
    }

    @Nested
    @DisplayName("3. Refund Integration")
    class RefundIntegrationTests {

        @Test
        @DisplayName("3.1 Genuine refund request returns populated refund ID")
        void testInitiateRefund() {
            PaymentRefundRequest req = PaymentRefundRequest.builder()
                    .providerPaymentId("pay_P4Test00000004")
                    .amount(BigDecimal.valueOf(500))
                    .currency("INR")
                    .reason("Customer request")
                    .build();

            PaymentRefundResult result = adapter.initiateRefund(req);

            assertNotNull(result);
            assertThat(result.getProviderRefundId()).startsWith("rfnd_");
            assertEquals("pay_P4Test00000004", result.getProviderPaymentId());
            assertEquals(PaymentNormalizedStatus.REFUNDED, result.getStatus());
        }
    }

    @Nested
    @DisplayName("4. Live Provider Error Translation")
    class LiveErrorTranslationTests {

        @Test
        @DisplayName("4.1 Explicit live mode with invalid credentials triggers AUTHENTICATION_FAILED")
        void testLiveModeInvalidCredentialsTranslatesToAuthFailed() throws Exception {
            com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
                    new java.net.InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/orders", exchange -> {
                byte[] body = "{\"error\":{\"code\":\"BAD_REQUEST_ERROR\",\"description\":\"Authentication failed\"}}"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(401, body.length);
                try (java.io.OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
            });
            server.start();
            try {
                org.springframework.test.util.ReflectionTestUtils.setField(
                        apiClient, "baseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
                apiClient.setExplicitMockMode(false);

                PaymentOrderRequest req = PaymentOrderRequest.builder()
                        .amount(BigDecimal.valueOf(500))
                        .currency("INR")
                        .planCode("PREMIUM")
                        .transactionNo("TXN-LIVE-FAIL")
                        .build();

                PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                        adapter.createPaymentOrder(req)
                );

                assertEquals(PaymentProviderType.RAZORPAY, ex.getProvider());
                assertEquals(PaymentErrorCategory.AUTHENTICATION_FAILED, ex.getCategory());
            } finally {
                server.stop(0);
            }
        }
    }
}
