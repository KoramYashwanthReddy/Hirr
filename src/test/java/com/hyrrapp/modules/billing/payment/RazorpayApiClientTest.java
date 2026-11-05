package com.hyrrapp.modules.billing.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HirrApp Module 04: Production-Grade Razorpay API Client Tests")
class RazorpayApiClientTest {

    private RazorpayApiClient apiClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String MOCK_KEY_ID = "rzp_test_mockkey12345";
    private static final String MOCK_KEY_SECRET = "mock_secret_key_rzp_12345";

    @BeforeEach
    void setUp() {
        apiClient = new RazorpayApiClient(objectMapper);
    }

    @Nested
    @DisplayName("1. Credential Validation & Fail-Closed Guard")
    class CredentialValidationTests {

        @Test
        @DisplayName("1.1 Null keyId throws INVALID_CONFIGURATION")
        void testNullKeyIdThrows() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createOrder(null, MOCK_KEY_SECRET, 500, "INR", "rec_001", Map.of())
            );
            assertEquals(PaymentProviderType.RAZORPAY, ex.getProvider());
            assertEquals(PaymentErrorCategory.INVALID_CONFIGURATION, ex.getCategory());
        }

        @Test
        @DisplayName("1.2 Blank keySecret throws INVALID_CONFIGURATION")
        void testBlankKeySecretThrows() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createOrder(MOCK_KEY_ID, "   ", 500, "INR", "rec_001", Map.of())
            );
            assertEquals(PaymentErrorCategory.INVALID_CONFIGURATION, ex.getCategory());
        }

        @Test
        @DisplayName("1.3 Negative or zero amount throws INVALID_REQUEST")
        void testInvalidAmountThrows() {
            PaymentProviderException ex1 = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createOrder(MOCK_KEY_ID, MOCK_KEY_SECRET, 0, "INR", "rec_001", Map.of())
            );
            assertEquals(PaymentErrorCategory.INVALID_REQUEST, ex1.getCategory());

            PaymentProviderException ex2 = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createOrder(MOCK_KEY_ID, MOCK_KEY_SECRET, -500, "INR", "rec_001", Map.of())
            );
            assertEquals(PaymentErrorCategory.INVALID_REQUEST, ex2.getCategory());
        }
    }

    @Nested
    @DisplayName("2. Order Creation & Mock Mode")
    class OrderCreationTests {

        @Test
        @DisplayName("2.1 createOrder in test/mock mode returns valid RazorpayOrderResponse")
        void testCreateOrderMock() {
            RazorpayApiClient.RazorpayOrderResponse response = apiClient.createOrder(
                    MOCK_KEY_ID, MOCK_KEY_SECRET, 500, "INR", "TXN-REC-101",
                    Map.of("planCode", "PREMIUM", "billingAccountId", "501")
            );

            assertNotNull(response);
            assertThat(response.getOrderId()).startsWith("order_");
            assertEquals(500, response.getAmountPaise());
            assertEquals("INR", response.getCurrency());
            assertEquals("created", response.getStatus());
            assertEquals("TXN-REC-101", response.getReceipt());
            assertNotNull(response.getRawJson());
        }

        @Test
        @DisplayName("2.2 fetchOrder in test/mock mode returns populated order details")
        void testFetchOrderMock() {
            RazorpayApiClient.RazorpayOrderResponse response = apiClient.fetchOrder(
                    MOCK_KEY_ID, MOCK_KEY_SECRET, "order_EKwxwAgItmmXdp"
            );

            assertNotNull(response);
            assertEquals("order_EKwxwAgItmmXdp", response.getOrderId());
            assertEquals("created", response.getStatus());
            assertEquals("INR", response.getCurrency());
        }

        @Test
        @DisplayName("2.3 Blank orderId on fetchOrder throws INVALID_REQUEST")
        void testBlankOrderIdThrows() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.fetchOrder(MOCK_KEY_ID, MOCK_KEY_SECRET, "")
            );
            assertEquals(PaymentErrorCategory.INVALID_REQUEST, ex.getCategory());
        }
    }

    @Nested
    @DisplayName("3. Payment Inspection & Refunds")
    class PaymentInspectionAndRefundTests {

        @Test
        @DisplayName("3.1 fetchPayment in test/mock mode returns payment details")
        void testFetchPaymentMock() {
            RazorpayApiClient.RazorpayPaymentResponse payment = apiClient.fetchPayment(
                    MOCK_KEY_ID, MOCK_KEY_SECRET, "pay_mock12345"
            );

            assertNotNull(payment);
            assertEquals("pay_mock12345", payment.getPaymentId());
            assertEquals("captured", payment.getStatus());
            assertTrue(payment.isCaptured());
        }

        @Test
        @DisplayName("3.2 Blank paymentId on fetchPayment throws INVALID_REQUEST")
        void testBlankPaymentIdThrows() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.fetchPayment(MOCK_KEY_ID, MOCK_KEY_SECRET, "   ")
            );
            assertEquals(PaymentErrorCategory.INVALID_REQUEST, ex.getCategory());
        }

        @Test
        @DisplayName("3.3 createRefund in test/mock mode returns processed refund")
        void testCreateRefundMock() {
            RazorpayApiClient.RazorpayRefundResponse refund = apiClient.createRefund(
                    MOCK_KEY_ID, MOCK_KEY_SECRET, "pay_mock12345", 500, "Customer cancellation"
            );

            assertNotNull(refund);
            assertThat(refund.getRefundId()).startsWith("rfnd_");
            assertEquals("pay_mock12345", refund.getPaymentId());
            assertEquals(500, refund.getAmountPaise());
            assertEquals("processed", refund.getStatus());
        }

        @Test
        @DisplayName("3.4 Blank paymentId on createRefund throws INVALID_REQUEST")
        void testBlankRefundPaymentIdThrows() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createRefund(MOCK_KEY_ID, MOCK_KEY_SECRET, "", 500, "test")
            );
            assertEquals(PaymentErrorCategory.INVALID_REQUEST, ex.getCategory());
        }
    }

    @Nested
    @DisplayName("4. Error Handling and Status Code Mapping")
    class ErrorHandlingTests {

        @Test
        @DisplayName("4.1 HTTP 400 maps to INVALID_REQUEST")
        void test400MapsToInvalidRequest() {
            String errorJson = "{\"error\":{\"code\":\"BAD_REQUEST_ERROR\",\"description\":\"Amount must be at least 100\"}}";
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.handleErrorResponse(400, errorJson)
            );
            assertEquals(PaymentErrorCategory.INVALID_REQUEST, ex.getCategory());
            assertTrue(ex.getMessage().contains("Amount must be at least 100"));
        }

        @Test
        @DisplayName("4.2 HTTP 401 maps to AUTHENTICATION_FAILED")
        void test401MapsToAuthFailed() {
            String errorJson = "{\"error\":{\"code\":\"BAD_REQUEST_ERROR\",\"description\":\"The id provided does not exist\"}}";
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.handleErrorResponse(401, errorJson)
            );
            assertEquals(PaymentErrorCategory.AUTHENTICATION_FAILED, ex.getCategory());
        }

        @Test
        @DisplayName("4.3 HTTP 429 maps to RATE_LIMIT_EXCEEDED")
        void test429MapsToRateLimited() {
            String errorJson = "{\"error\":{\"code\":\"RATE_LIMIT_ERROR\",\"description\":\"Too many requests\"}}";
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.handleErrorResponse(429, errorJson)
            );
            assertEquals(PaymentErrorCategory.RATE_LIMIT_EXCEEDED, ex.getCategory());
            assertTrue(ex.isTransientError());
        }

        @Test
        @DisplayName("4.4 HTTP 500/503 maps to PROVIDER_UNAVAILABLE")
        void test500MapsToProviderUnavailable() {
            String errorJson = "{\"error\":{\"code\":\"SERVER_ERROR\",\"description\":\"Gateway down\"}}";
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.handleErrorResponse(503, errorJson)
            );
            assertEquals(PaymentErrorCategory.PROVIDER_UNAVAILABLE, ex.getCategory());
            assertTrue(ex.isTransientError());
        }
    }

    @Nested
    @DisplayName("5. Recurring Payment API Tests")
    class RecurringPaymentApiTests {

        @Test
        @DisplayName("5.1 Recurring payment fails closed when token or mandate is blank")
        void testBlankTokenThrowsInvalidRequest() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createRecurringPayment(MOCK_KEY_ID, MOCK_KEY_SECRET, "cust_123", "   ", "order_123", 500, "INR", "Renewal", Map.of())
            );
            assertEquals(PaymentErrorCategory.INVALID_REQUEST, ex.getCategory());
        }

        @Test
        @DisplayName("5.2 Successful mock recurring charge returns captured payment with valid ID")
        void testSuccessfulRecurringCharge() {
            RazorpayApiClient.RazorpayRecurringResponse resp = apiClient.createRecurringPayment(
                    MOCK_KEY_ID, MOCK_KEY_SECRET, "cust_123", "token_card_abc", "order_test_123", 500, "INR", "Renewal", Map.of()
            );

            assertNotNull(resp);
            assertTrue(resp.getPaymentId().startsWith("pay_"));
            assertEquals("order_test_123", resp.getOrderId());
            assertEquals(500, resp.getAmountPaise());
            assertEquals("captured", resp.getStatus());
            assertTrue(resp.isCaptured());
        }

        @Test
        @DisplayName("5.3 Card decline simulation throws PAYMENT_DECLINED")
        void testCardDeclineSimulation() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createRecurringPayment(MOCK_KEY_ID, MOCK_KEY_SECRET, "cust_123", "token_decline_card", "order_test_123", 500, "INR", "Renewal", Map.of())
            );
            assertEquals(PaymentErrorCategory.PAYMENT_DECLINED, ex.getCategory());
        }

        @Test
        @DisplayName("5.4 Timeout simulation throws TIMEOUT category")
        void testTimeoutSimulation() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class, () ->
                    apiClient.createRecurringPayment(MOCK_KEY_ID, MOCK_KEY_SECRET, "cust_timeout", "token_card_abc", "order_test_123", 500, "INR", "Renewal", Map.of())
            );
            assertEquals(PaymentErrorCategory.TIMEOUT, ex.getCategory());
        }
    }
}
