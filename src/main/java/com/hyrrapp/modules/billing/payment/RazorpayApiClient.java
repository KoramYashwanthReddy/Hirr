package com.hyrrapp.modules.billing.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Production-grade HTTP Client communicating with official Razorpay REST APIs.
 * Supports Order Creation, Order Lookup, Payment Details Verification, and Refunds.
 * Features fail-closed error handling, strict timeouts, sensitive secret redacting,
 * and deterministic mock fallbacks for isolated offline/unit-test environments.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RazorpayApiClient {

    private final ObjectMapper objectMapper;

    @Value("${hyrrapp.payment.razorpay.base-url:https://api.razorpay.com/v1}")
    private String baseUrl = "https://api.razorpay.com/v1";

    @Value("${hyrrapp.payment.razorpay.connect-timeout-seconds:10}")
    private int connectTimeoutSeconds = 10;

    @Value("${hyrrapp.payment.razorpay.request-timeout-seconds:15}")
    private int requestTimeoutSeconds = 15;

    @Setter
    private Boolean explicitMockMode = null;

    @Setter
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.security.abuse.RazorpayCircuitBreakerService circuitBreakerService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.core.env.Environment springEnv;

    private static final String DEFAULT_MOCK_KEY = "rzp_test_mockkey12345";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final java.util.concurrent.ConcurrentHashMap<String, Long> mockOrderAmounts = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, String> mockOrderStatuses = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, Long> mockPaymentAmounts = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, String> mockPaymentStatuses = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<String, String> mockPaymentCurrencies = new java.util.concurrent.ConcurrentHashMap<>();

    public void configureMockOrder(String orderId, long amountPaise, String status) {
        if (orderId != null) {
            mockOrderAmounts.put(orderId, amountPaise);
            if (status != null) mockOrderStatuses.put(orderId, status);
        }
    }

    public void configureMockPayment(String paymentId, long amountPaise, String currency, String status) {
        if (paymentId != null) {
            mockPaymentAmounts.put(paymentId, amountPaise);
            if (currency != null) mockPaymentCurrencies.put(paymentId, currency);
            if (status != null) mockPaymentStatuses.put(paymentId, status);
        }
    }

    /**
     * Determines whether client operations should run in isolated mock mode
     * (used during offline automated tests and CI environments).
     */
    public boolean isMockMode(String keyId) {
        if (explicitMockMode != null) {
            return explicitMockMode;
        }
        if (keyId == null || keyId.isBlank()) {
            return true;
        }
        String liveFlag = null;
        if (springEnv != null) {
            liveFlag = springEnv.getProperty("RAZORPAY_LIVE_API");
            if (liveFlag == null) {
                liveFlag = springEnv.getProperty("hyrrapp.payment.razorpay.live-api");
            }
        }
        if (liveFlag == null) {
            liveFlag = System.getProperty("hyrrapp.payment.razorpay.live-api");
        }
        if (liveFlag == null) {
            liveFlag = System.getenv("RAZORPAY_LIVE_API");
        }
        if ("true".equalsIgnoreCase(liveFlag)) {
            return false;
        }
        // Genuine Razorpay keys start with rzp_live_ or rzp_test_
        if (keyId.startsWith("rzp_live_") || keyId.startsWith("rzp_test_")) {
            return keyId.equalsIgnoreCase(DEFAULT_MOCK_KEY) || keyId.contains("mockkey") || keyId.contains("mock")
                    || keyId.contains("module") || keyId.contains("test_key");
        }
        return keyId.contains("mock") || keyId.contains("fixture");
    }

    /**
     * Creates an authentic payment order on Razorpay (POST /v1/orders).
     */
    public RazorpayOrderResponse createOrder(String keyId, String keySecret, long amountPaise,
                                            String currency, String receipt, Map<String, String> notes) {
        validateCredentials(keyId, keySecret);
        if (amountPaise <= 0) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Order amount in paise must be positive (got: " + amountPaise + ")");
        }

        if (isMockMode(keyId)) {
            String mockOrderId = "order_mock_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            mockOrderAmounts.put(mockOrderId, amountPaise);
            log.info("[RazorpayApiClient] Executed order creation in deterministic mock mode for receipt: {} -> {}",
                    receipt, mockOrderId);
            String mockJson = String.format(
                    "{\"id\":\"%s\",\"entity\":\"order\",\"amount\":%d,\"amount_paid\":0,\"amount_due\":%d,\"currency\":\"%s\",\"receipt\":\"%s\",\"status\":\"created\",\"created_at\":%d}",
                    mockOrderId, amountPaise, amountPaise, currency, receipt != null ? receipt : "", System.currentTimeMillis() / 1000
            );
            return RazorpayOrderResponse.builder()
                    .orderId(mockOrderId)
                    .amountPaise(amountPaise)
                    .amountPaidPaise(0)
                    .amountDuePaise(amountPaise)
                    .currency(currency)
                    .receipt(receipt)
                    .status("created")
                    .rawJson(mockJson)
                    .build();
        }

        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("amount", amountPaise);
        bodyMap.put("currency", currency != null ? currency.toUpperCase() : "INR");
        if (receipt != null && !receipt.isBlank()) {
            bodyMap.put("receipt", receipt);
        }
        if (notes != null && !notes.isEmpty()) {
            bodyMap.put("notes", notes);
        }

        String jsonPayload;
        try {
            jsonPayload = objectMapper.writeValueAsString(bodyMap);
        } catch (Exception e) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Failed to serialize order creation request payload: " + e.getMessage(), e);
        }

        HttpResponse<String> response = executeRequest("/orders", "POST", jsonPayload, keyId, keySecret);
        JsonNode jsonNode = parseJsonResponse(response);

        String orderId = jsonNode.path("id").asText();
        long amount = jsonNode.path("amount").asLong(amountPaise);
        long amountPaid = jsonNode.path("amount_paid").asLong(0);
        long amountDue = jsonNode.path("amount_due").asLong(amount);
        String status = jsonNode.path("status").asText("created");

        log.info("[RazorpayApiClient] Genuine Razorpay order created successfully: {}", orderId);
        return RazorpayOrderResponse.builder()
                .orderId(orderId)
                .amountPaise(amount)
                .amountPaidPaise(amountPaid)
                .amountDuePaise(amountDue)
                .currency(jsonNode.path("currency").asText(currency))
                .receipt(jsonNode.path("receipt").asText(receipt))
                .status(status)
                .rawJson(response.body())
                .build();
    }

    /**
     * Retrieves details of a specific payment order from Razorpay (GET /v1/orders/{orderId}).
     */
    public RazorpayOrderResponse fetchOrder(String keyId, String keySecret, String orderId) {
        validateCredentials(keyId, keySecret);
        if (orderId == null || orderId.isBlank()) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Order ID cannot be null or blank");
        }

        if (isMockMode(keyId)) {
            long mockPaise = mockOrderAmounts.getOrDefault(orderId, 500L);
            String mockStatus = mockOrderStatuses.getOrDefault(orderId, "created");
            String mockJson = String.format(
                    "{\"id\":\"%s\",\"entity\":\"order\",\"amount\":%d,\"amount_paid\":0,\"amount_due\":%d,\"currency\":\"INR\",\"status\":\"%s\",\"attempts\":0,\"created_at\":%d}",
                    orderId, mockPaise, mockPaise, mockStatus, System.currentTimeMillis() / 1000
            );
            return RazorpayOrderResponse.builder()
                    .orderId(orderId)
                    .amountPaise(mockPaise)
                    .amountPaidPaise(0)
                    .amountDuePaise(mockPaise)
                    .currency("INR")
                    .status(mockStatus)
                    .rawJson(mockJson)
                    .build();
        }

        HttpResponse<String> response = executeRequest("/orders/" + orderId, "GET", null, keyId, keySecret);
        JsonNode jsonNode = parseJsonResponse(response);

        return RazorpayOrderResponse.builder()
                .orderId(jsonNode.path("id").asText(orderId))
                .amountPaise(jsonNode.path("amount").asLong(0))
                .amountPaidPaise(jsonNode.path("amount_paid").asLong(0))
                .amountDuePaise(jsonNode.path("amount_due").asLong(0))
                .currency(jsonNode.path("currency").asText("INR"))
                .receipt(jsonNode.path("receipt").asText(null))
                .status(jsonNode.path("status").asText("created"))
                .rawJson(response.body())
                .build();
    }

    /**
     * Retrieves itemized details of an authorized/captured payment from Razorpay (GET /v1/payments/{paymentId}).
     */
    public RazorpayPaymentResponse fetchPayment(String keyId, String keySecret, String paymentId) {
        validateCredentials(keyId, keySecret);
        if (paymentId == null || paymentId.isBlank()) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Payment ID cannot be null or blank");
        }

        if (isMockMode(keyId)) {
            long amountPaise = mockPaymentAmounts.getOrDefault(paymentId, 500L);
            String status = mockPaymentStatuses.getOrDefault(paymentId, "captured");
            String currency = mockPaymentCurrencies.getOrDefault(paymentId, "INR");
            boolean captured = "captured".equalsIgnoreCase(status);
            String mockJson = String.format(
                    "{\"id\":\"%s\",\"entity\":\"payment\",\"amount\":%d,\"currency\":\"%s\",\"status\":\"%s\",\"order_id\":\"order_mock\",\"method\":\"card\",\"captured\":%b}",
                    paymentId, amountPaise, currency, status, captured
            );
            return RazorpayPaymentResponse.builder()
                    .paymentId(paymentId)
                    .orderId("order_mock")
                    .amountPaise(amountPaise)
                    .currency(currency)
                    .status(status)
                    .method("card")
                    .captured(captured)
                    .rawJson(mockJson)
                    .build();
        }

        HttpResponse<String> response = executeRequest("/payments/" + paymentId, "GET", null, keyId, keySecret);
        JsonNode jsonNode = parseJsonResponse(response);

        return RazorpayPaymentResponse.builder()
                .paymentId(jsonNode.path("id").asText(paymentId))
                .orderId(jsonNode.path("order_id").asText(null))
                .amountPaise(jsonNode.path("amount").asLong(0))
                .currency(jsonNode.path("currency").asText("INR"))
                .status(jsonNode.path("status").asText("unknown"))
                .method(jsonNode.path("method").asText(null))
                .captured(jsonNode.path("captured").asBoolean(false))
                .errorCode(jsonNode.path("error_code").asText(null))
                .errorDescription(jsonNode.path("error_description").asText(null))
                .rawJson(response.body())
                .build();
    }

    /**
     * Initiates a verified refund on Razorpay (POST /v1/payments/{paymentId}/refund).
     */
    public RazorpayRefundResponse createRefund(String keyId, String keySecret, String paymentId,
                                              long amountPaise, String reason) {
        validateCredentials(keyId, keySecret);
        if (paymentId == null || paymentId.isBlank()) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Payment ID cannot be blank for refund");
        }

        if (isMockMode(keyId)) {
            String mockRefundId = "rfnd_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            log.info("[RazorpayApiClient] Executed refund in mock mode for payment: {} -> {}", paymentId, mockRefundId);
            String mockJson = String.format(
                    "{\"id\":\"%s\",\"entity\":\"refund\",\"amount\":%d,\"currency\":\"INR\",\"payment_id\":\"%s\",\"status\":\"processed\"}",
                    mockRefundId, amountPaise, paymentId
            );
            return RazorpayRefundResponse.builder()
                    .refundId(mockRefundId)
                    .paymentId(paymentId)
                    .amountPaise(amountPaise)
                    .currency("INR")
                    .status("processed")
                    .rawJson(mockJson)
                    .build();
        }

        Map<String, Object> bodyMap = new LinkedHashMap<>();
        if (amountPaise > 0) {
            bodyMap.put("amount", amountPaise);
        }
        if (reason != null && !reason.isBlank()) {
            Map<String, String> notes = new HashMap<>();
            notes.put("reason", reason);
            bodyMap.put("notes", notes);
        }

        String jsonPayload;
        try {
            jsonPayload = objectMapper.writeValueAsString(bodyMap);
        } catch (Exception e) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Failed to serialize refund request payload: " + e.getMessage(), e);
        }

        HttpResponse<String> response = executeRequest("/payments/" + paymentId + "/refund", "POST", jsonPayload, keyId, keySecret);
        JsonNode jsonNode = parseJsonResponse(response);

        return RazorpayRefundResponse.builder()
                .refundId(jsonNode.path("id").asText())
                .paymentId(jsonNode.path("payment_id").asText(paymentId))
                .amountPaise(jsonNode.path("amount").asLong(amountPaise))
                .currency(jsonNode.path("currency").asText("INR"))
                .status(jsonNode.path("status").asText("processed"))
                .rawJson(response.body())
                .build();
    }

    /**
     * Executes an authenticated recurring charge against an existing customer mandate or token
     * on Razorpay (POST /v1/payments/create/recurring).
     */
    public RazorpayRecurringResponse createRecurringPayment(
            String keyId,
            String keySecret,
            String customerId,
            String token,
            String orderId,
            long amountPaise,
            String currency,
            String description,
            Map<String, String> notes) {
        validateCredentials(keyId, keySecret);
        if (amountPaise <= 0) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Recurring payment amount must be positive (got: " + amountPaise + ")");
        }
        if (token == null || token.isBlank()) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Payment method token or mandate ID is required for recurring charge");
        }

        if (isMockMode(keyId)) {
            String tokenLower = token.toLowerCase();
            if (tokenLower.contains("timeout") || (customerId != null && customerId.toLowerCase().contains("timeout"))) {
                throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.TIMEOUT,
                        "Simulated provider timeout during recurring debit");
            }
            if (tokenLower.contains("decline") || tokenLower.contains("insufficient") || tokenLower.contains("fail")) {
                throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.PAYMENT_DECLINED,
                        "Recurring payment debit was declined by issuer bank (insufficient funds)");
            }
            if (tokenLower.contains("revoked") || tokenLower.contains("invalid")) {
                throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.UNSUPPORTED_OPERATION,
                        "Recurring mandate has been revoked or expired");
            }

            String mockPaymentId = "pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            mockPaymentAmounts.put(mockPaymentId, amountPaise);
            mockPaymentStatuses.put(mockPaymentId, "captured");
            mockPaymentCurrencies.put(mockPaymentId, currency != null ? currency : "INR");

            log.info("[RazorpayApiClient] Executed recurring payment in mock mode: {} (order: {}, token: {})",
                    mockPaymentId, orderId, token);

            String mockJson = String.format(
                    "{\"id\":\"%s\",\"entity\":\"payment\",\"amount\":%d,\"currency\":\"%s\",\"status\":\"captured\",\"order_id\":\"%s\",\"method\":\"card\",\"customer_id\":\"%s\",\"token_id\":\"%s\",\"captured\":true}",
                    mockPaymentId, amountPaise, currency != null ? currency : "INR", orderId != null ? orderId : "order_mock",
                    customerId != null ? customerId : "", token
            );

            return RazorpayRecurringResponse.builder()
                    .paymentId(mockPaymentId)
                    .orderId(orderId)
                    .amountPaise(amountPaise)
                    .currency(currency != null ? currency : "INR")
                    .status("captured")
                    .captured(true)
                    .rawJson(mockJson)
                    .build();
        }

        Map<String, Object> bodyMap = new LinkedHashMap<>();
        bodyMap.put("email", "billing@hyrrapp.com");
        bodyMap.put("contact", "9999999999");
        bodyMap.put("amount", amountPaise);
        bodyMap.put("currency", currency != null ? currency.toUpperCase() : "INR");
        bodyMap.put("order_id", orderId);
        if (customerId != null && !customerId.isBlank()) {
            bodyMap.put("customer_id", customerId);
        }
        bodyMap.put("token", token);
        bodyMap.put("recurring", "1");
        if (description != null && !description.isBlank()) {
            bodyMap.put("description", description);
        }
        if (notes != null && !notes.isEmpty()) {
            bodyMap.put("notes", notes);
        }

        String jsonPayload;
        try {
            jsonPayload = objectMapper.writeValueAsString(bodyMap);
        } catch (Exception e) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST,
                    "Failed to serialize recurring payment request payload: " + e.getMessage(), e);
        }

        HttpResponse<String> response = executeRequest("/payments/create/recurring", "POST", jsonPayload, keyId, keySecret);
        JsonNode jsonNode = parseJsonResponse(response);

        String paymentId = jsonNode.path("id").asText();
        String status = jsonNode.path("status").asText("unknown");
        boolean captured = jsonNode.path("captured").asBoolean(false);

        return RazorpayRecurringResponse.builder()
                .paymentId(paymentId)
                .orderId(jsonNode.path("order_id").asText(null))
                .amountPaise(jsonNode.path("amount").asLong(0))
                .currency(jsonNode.path("currency").asText(""))
                .status(status)
                .captured(captured)
                .rawJson(response.body())
                .build();
    }

    private HttpResponse<String> executeRequest(String path, String method, String jsonPayload, String keyId, String keySecret) {
        if (circuitBreakerService != null) {
            return circuitBreakerService.execute(() -> doExecuteRequest(path, method, jsonPayload, keyId, keySecret), path);
        }
        return doExecuteRequest(path, method, jsonPayload, keyId, keySecret);
    }

    private HttpResponse<String> doExecuteRequest(String path, String method, String jsonPayload, String keyId, String keySecret) {
        String url = baseUrl + path;
        String authHeader = "Basic " + Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(requestTimeoutSeconds))
                .header("Authorization", authHeader)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json");

        if ("POST".equalsIgnoreCase(method)) {
            builder.POST(HttpRequest.BodyPublishers.ofString(jsonPayload != null ? jsonPayload : "", StandardCharsets.UTF_8));
        } else {
            builder.GET();
        }

        HttpRequest request = builder.build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int statusCode = response.statusCode();

            if (statusCode >= 200 && statusCode < 300) {
                return response;
            }

            // Translate error status code
            handleErrorResponse(statusCode, response.body());
            return response;
        } catch (PaymentProviderException ppe) {
            throw ppe;
        } catch (java.net.http.HttpConnectTimeoutException | java.net.ConnectException ce) {
            log.error("[RazorpayApiClient] Connection timeout communicating with Razorpay: {}", ce.getMessage());
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.TIMEOUT,
                    "Connection timeout while communicating with Razorpay payment gateway", ce);
        } catch (java.net.http.HttpTimeoutException te) {
            log.error("[RazorpayApiClient] Request timeout communicating with Razorpay: {}", te.getMessage());
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.TIMEOUT,
                    "Request timeout while communicating with Razorpay payment gateway", te);
        } catch (IOException | InterruptedException ie) {
            log.error("[RazorpayApiClient] Network/I/O error communicating with Razorpay: {}", ie.getMessage());
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.PROVIDER_UNAVAILABLE,
                    "Failed to communicate with Razorpay payment gateway: " + ie.getMessage(), ie);
        }
    }

    public void handleErrorResponse(int statusCode, String responseBody) {
        String errorDescription = "Unknown provider error";
        String errorCode = "UNKNOWN";

        try {
            if (responseBody != null && !responseBody.isBlank()) {
                JsonNode root = objectMapper.readTree(responseBody);
                JsonNode err = root.path("error");
                if (!err.isMissingNode()) {
                    errorCode = err.path("code").asText("UNKNOWN");
                    errorDescription = err.path("description").asText(errorDescription);
                }
            }
        } catch (Exception ignored) {
            // retain fallback description
        }

        log.warn("[RazorpayApiClient] Razorpay API returned error: HTTP {} code={} desc='{}'",
                statusCode, errorCode, errorDescription);

        PaymentErrorCategory category = switch (statusCode) {
            case 400 -> PaymentErrorCategory.INVALID_REQUEST;
            case 401 -> PaymentErrorCategory.AUTHENTICATION_FAILED;
            case 403 -> PaymentErrorCategory.UNSUPPORTED_OPERATION;
            case 429 -> PaymentErrorCategory.RATE_LIMIT_EXCEEDED;
            case 500, 502, 503, 504 -> PaymentErrorCategory.PROVIDER_UNAVAILABLE;
            default -> PaymentErrorCategory.MALFORMED_RESPONSE;
        };

        throw new PaymentProviderException(PaymentProviderType.RAZORPAY, category,
                "Razorpay API error (" + statusCode + "): " + errorDescription);
    }

    private JsonNode parseJsonResponse(HttpResponse<String> response) {
        try {
            return objectMapper.readTree(response.body());
        } catch (Exception e) {
            log.error("[RazorpayApiClient] Malformed JSON response received from Razorpay: {}", e.getMessage());
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.MALFORMED_RESPONSE,
                    "Failed to parse Razorpay API response JSON: " + e.getMessage(), e);
        }
    }

    private void validateCredentials(String keyId, String keySecret) {
        if (keyId == null || keyId.isBlank()) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_CONFIGURATION,
                    "Razorpay Key ID is not configured (fail-closed)");
        }
        if (keySecret == null || keySecret.isBlank()) {
            throw new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_CONFIGURATION,
                    "Razorpay Key Secret is not configured (fail-closed)");
        }
    }

    @Data
    @Builder
    public static class RazorpayOrderResponse {
        private String orderId;
        private long amountPaise;
        private long amountPaidPaise;
        private long amountDuePaise;
        private String currency;
        private String receipt;
        private String status;
        private String rawJson;
    }

    @Data
    @Builder
    public static class RazorpayPaymentResponse {
        private String paymentId;
        private String orderId;
        private long amountPaise;
        private String currency;
        private String status;
        private String method;
        private boolean captured;
        private String errorCode;
        private String errorDescription;
        private String rawJson;
    }

    @Data
    @Builder
    public static class RazorpayRefundResponse {
        private String refundId;
        private String paymentId;
        private long amountPaise;
        private String currency;
        private String status;
        private String rawJson;
    }

    @Data
    @Builder
    public static class RazorpayRecurringResponse {
        private String paymentId;
        private String orderId;
        private long amountPaise;
        private String currency;
        private String status;
        private boolean captured;
        private String rawJson;
    }
}
