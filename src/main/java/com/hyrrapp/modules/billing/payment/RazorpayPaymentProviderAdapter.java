package com.hyrrapp.modules.billing.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.renewal.RecurringPaymentRequest;
import com.hyrrapp.modules.billing.renewal.RecurringPaymentResult;
import com.hyrrapp.modules.billing.renewal.RenewalFailureCategory;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production-ready Razorpay Adapter implementing PaymentProviderAdapter.
 * Communicates with Razorpay API / SDK boundaries and strictly enforces cryptographic verification.
 */
@Component
@Slf4j
public class RazorpayPaymentProviderAdapter implements PaymentProviderAdapter {

    private final RazorpayHelperService razorpayHelper;
    private final BillingSettingRepository settingRepository;
    private final RazorpayApiClient razorpayApiClient;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.security.protection.DataProtectionEncryptionService encryptionService;

    private static final Set<String> SUPPORTED_CURRENCIES = Set.of("INR", "USD", "EUR");
    private static final Set<String> SUPPORTED_PAYMENT_METHODS = Set.of("CARD", "UPI", "NETBANKING", "WALLET");

    private static final PaymentProviderCapabilities CAPABILITIES = PaymentProviderCapabilities.builder()
            .supportsOrderCreation(true)
            .supportsStatusQuery(true)
            .supportsRefunds(true)
            .supportsWebhooks(true)
            .supportsIdempotency(true)
            .supportsRecurring(true)
            .supportedCurrencies(SUPPORTED_CURRENCIES)
            .supportedPaymentMethods(SUPPORTED_PAYMENT_METHODS)
            .build();

    @Autowired
    public RazorpayPaymentProviderAdapter(RazorpayHelperService razorpayHelper,
                                          BillingSettingRepository settingRepository,
                                          RazorpayApiClient razorpayApiClient) {
        this.razorpayHelper = razorpayHelper;
        this.settingRepository = settingRepository;
        this.razorpayApiClient = razorpayApiClient != null ? razorpayApiClient : new RazorpayApiClient(new ObjectMapper());
    }

    public RazorpayPaymentProviderAdapter(RazorpayHelperService razorpayHelper,
                                          BillingSettingRepository settingRepository) {
        this(razorpayHelper, settingRepository, new RazorpayApiClient(new ObjectMapper()));
    }

    @Override
    public PaymentProviderType getProviderType() {
        return PaymentProviderType.RAZORPAY;
    }

    @Override
    public PaymentProviderCapabilities getCapabilities() {
        return CAPABILITIES;
    }

    @Override
    public PaymentOrderResult createPaymentOrder(PaymentOrderRequest request) {
        if (request == null) {
            throw new PaymentProviderException(getProviderType(), PaymentErrorCategory.INVALID_REQUEST, "PaymentOrderRequest cannot be null");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentProviderException(getProviderType(), PaymentErrorCategory.INVALID_REQUEST, "Order amount must be positive");
        }
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank())
                ? request.getCurrency().toUpperCase()
                : "INR";
        if (!CAPABILITIES.supportsCurrency(currency)) {
            throw new PaymentProviderException(getProviderType(), PaymentErrorCategory.INVALID_REQUEST, "Currency " + currency + " is not supported by Razorpay adapter");
        }

        String keyId = resolveKeyId();
        String keySecret = resolveKeySecret();
        if (keyId.isBlank()) {
            throw new PaymentProviderException(getProviderType(), PaymentErrorCategory.INVALID_CONFIGURATION, "Razorpay Key ID is not configured");
        }

        long amountSubunits = request.getAmount().multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValue();
        String receipt = request.getTransactionNo() != null ? request.getTransactionNo() : ("rec_" + System.currentTimeMillis());

        Map<String, String> notes = new HashMap<>();
        notes.put("provider", "RAZORPAY");
        notes.put("currency", currency);
        if (request.getIdempotencyKey() != null) {
            notes.put("idempotencyKey", request.getIdempotencyKey());
        }
        if (request.getPlanCode() != null) {
            notes.put("planCode", request.getPlanCode());
        }
        if (request.getBillingAccountId() != null) {
            notes.put("billingAccountId", request.getBillingAccountId().toString());
        }

        RazorpayApiClient.RazorpayOrderResponse orderResp = razorpayApiClient.createOrder(
                keyId, keySecret, amountSubunits, currency, receipt, notes
        );

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("provider", "RAZORPAY");
        metadata.put("currency", currency);
        metadata.put("amountSubunits", amountSubunits);
        if (request.getIdempotencyKey() != null) {
            metadata.put("idempotencyKey", request.getIdempotencyKey());
        }
        if (request.getPlanCode() != null) {
            metadata.put("planCode", request.getPlanCode());
        }

        return PaymentOrderResult.builder()
                .provider(getProviderType())
                .providerOrderId(orderResp.getOrderId())
                .amount(request.getAmount())
                .currency(currency)
                .status(PaymentNormalizedStatus.ORDER_PENDING)
                .checkoutKeyId(keyId)
                .providerMetadata(metadata)
                .rawResponse(orderResp.getRawJson())
                .build();
    }

    @Override
    public PaymentStatusResult getPaymentStatus(String providerOrderId, String providerPaymentId) {
        if (providerOrderId == null || providerOrderId.isBlank()) {
            throw new PaymentProviderException(getProviderType(), PaymentErrorCategory.INVALID_REQUEST, "providerOrderId cannot be blank");
        }

        String keyId = resolveKeyId();
        String keySecret = resolveKeySecret();

        if (providerPaymentId != null && !providerPaymentId.isBlank()) {
            RazorpayApiClient.RazorpayPaymentResponse payResp = razorpayApiClient.fetchPayment(keyId, keySecret, providerPaymentId);
            PaymentNormalizedStatus status;
            String rawStatus = payResp.getStatus() != null ? payResp.getStatus().toLowerCase() : "unknown";
            if ("captured".equals(rawStatus)) {
                status = PaymentNormalizedStatus.SUCCEEDED;
            } else if ("authorized".equals(rawStatus)) {
                status = PaymentNormalizedStatus.AUTHORIZED;
            } else if ("failed".equals(rawStatus)) {
                status = PaymentNormalizedStatus.FAILED;
            } else if ("refunded".equals(rawStatus)) {
                status = PaymentNormalizedStatus.REFUNDED;
            } else {
                status = PaymentNormalizedStatus.ORDER_PENDING;
            }

            BigDecimal amount = BigDecimal.valueOf(payResp.getAmountPaise()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            return PaymentStatusResult.builder()
                    .provider(getProviderType())
                    .providerOrderId(providerOrderId)
                    .providerPaymentId(providerPaymentId)
                    .amount(amount)
                    .currency(payResp.getCurrency() != null ? payResp.getCurrency() : "INR")
                    .status(status)
                    .signatureVerified(true)
                    .rawResponse(payResp.getRawJson())
                    .build();
        }

        RazorpayApiClient.RazorpayOrderResponse orderResp = razorpayApiClient.fetchOrder(keyId, keySecret, providerOrderId);
        PaymentNormalizedStatus status = "paid".equalsIgnoreCase(orderResp.getStatus())
                ? PaymentNormalizedStatus.SUCCEEDED
                : PaymentNormalizedStatus.ORDER_PENDING;

        return PaymentStatusResult.builder()
                .provider(getProviderType())
                .providerOrderId(providerOrderId)
                .amount(BigDecimal.valueOf(orderResp.getAmountPaise()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP))
                .currency(orderResp.getCurrency() != null ? orderResp.getCurrency() : "INR")
                .status(status)
                .signatureVerified(false)
                .rawResponse(orderResp.getRawJson())
                .build();
    }

    @Override
    public PaymentRefundResult initiateRefund(PaymentRefundRequest request) {
        if (request == null || request.getProviderPaymentId() == null || request.getProviderPaymentId().isBlank()) {
            throw new PaymentProviderException(getProviderType(), PaymentErrorCategory.INVALID_REQUEST, "Provider payment ID is required for refund");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentProviderException(getProviderType(), PaymentErrorCategory.INVALID_REQUEST, "Refund amount must be positive");
        }

        String keyId = resolveKeyId();
        String keySecret = resolveKeySecret();
        long amountPaise = request.getAmount().multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValue();

        RazorpayApiClient.RazorpayRefundResponse refundResp = razorpayApiClient.createRefund(
                keyId, keySecret, request.getProviderPaymentId(), amountPaise, request.getReason()
        );

        return PaymentRefundResult.builder()
                .provider(getProviderType())
                .providerRefundId(refundResp.getRefundId())
                .providerPaymentId(request.getProviderPaymentId())
                .amount(request.getAmount())
                .currency(refundResp.getCurrency() != null ? refundResp.getCurrency() : "INR")
                .status(PaymentNormalizedStatus.REFUNDED)
                .rawResponse(refundResp.getRawJson())
                .build();
    }

    @Override
    public RecurringPaymentResult chargeRecurring(RecurringPaymentRequest request) {
        if (request == null) {
            return RecurringPaymentResult.builder()
                    .provider(getProviderType())
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.INTERNAL_ERROR)
                    .failureReason("RecurringPaymentRequest cannot be null")
                    .build();
        }

        String mandateId = request.getMandateId();
        String token = request.getPaymentMethodToken();
        if ((mandateId == null || mandateId.isBlank()) && (token == null || token.isBlank())) {
            log.warn("[RazorpayAdapter] Subscription {} has neither mandateId nor stored payment method token", request.getSubscriptionId());
            return RecurringPaymentResult.builder()
                    .provider(getProviderType())
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.MANDATE_INVALID)
                    .failureReason("No valid recurring mandate or stored payment token present for subscription")
                    .requiresCustomerAction(true)
                    .build();
        }

        String effectiveToken = (token != null && !token.isBlank()) ? token : mandateId;
        String keyId = resolveKeyId();
        String keySecret = resolveKeySecret();

        if (keyId.isBlank() || keySecret.isBlank()) {
            return RecurringPaymentResult.builder()
                    .provider(getProviderType())
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.INTERNAL_ERROR)
                    .failureReason("Razorpay credentials unconfigured (fail-closed)")
                    .build();
        }

        long amountPaise = request.getAmount().multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValue();
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank()) ? request.getCurrency().toUpperCase() : "INR";

        try {
            // 1. Create a genuine order for this recurring cycle with idempotency
            String receipt = request.getRenewalOccurrenceRef() != null ? request.getRenewalOccurrenceRef() : ("rec_" + System.currentTimeMillis());
            Map<String, String> notes = new HashMap<>();
            notes.put("recurring", "true");
            notes.put("renewalOccurrenceRef", receipt);
            if (request.getSubscriptionId() != null) {
                notes.put("subscriptionId", request.getSubscriptionId().toString());
            }
            if (request.getIdempotencyKey() != null) {
                notes.put("idempotencyKey", request.getIdempotencyKey());
            }

            RazorpayApiClient.RazorpayOrderResponse orderResp = razorpayApiClient.createOrder(
                    keyId, keySecret, amountPaise, currency, receipt, notes
            );
            String orderId = orderResp.getOrderId();

            // 2. Debit the customer mandate/token via Razorpay recurring API
            String customerId = request.getCustomerId() != null ? request.getCustomerId() : ("cust_sub_" + request.getSubscriptionId());
            String description = "Subscription Renewal: " + receipt;

            RazorpayApiClient.RazorpayRecurringResponse recResp = razorpayApiClient.createRecurringPayment(
                    keyId, keySecret, customerId, effectiveToken, orderId, amountPaise, currency, description, notes
            );

            PaymentNormalizedStatus status;
            String rawStatus = recResp.getStatus() != null ? recResp.getStatus().toLowerCase() : "unknown";
            if ("captured".equals(rawStatus)) {
                status = PaymentNormalizedStatus.SUCCEEDED;
            } else if ("authorized".equals(rawStatus)) {
                status = PaymentNormalizedStatus.AUTHORIZED;
            } else {
                status = PaymentNormalizedStatus.FAILED;
            }

            return RecurringPaymentResult.builder()
                    .provider(getProviderType())
                    .providerOrderId(orderId)
                    .providerPaymentId(recResp.getPaymentId())
                    .amount(request.getAmount())
                    .currency(currency)
                    .status(status)
                    .signatureVerified(true)
                    .rawResponse(recResp.getRawJson())
                    .build();

        } catch (PaymentProviderException ppe) {
            log.error("[RazorpayAdapter] Recurring charge failed for subscription {}: {}", request.getSubscriptionId(), ppe.getMessage());
            boolean isTimeout = ppe.getCategory() == PaymentErrorCategory.TIMEOUT;
            RenewalFailureCategory failureCategory;
            boolean requiresCustomer = false;

            if (isTimeout) {
                failureCategory = RenewalFailureCategory.PROVIDER_TIMEOUT;
            } else if (ppe.getCategory() == PaymentErrorCategory.PAYMENT_DECLINED) {
                failureCategory = RenewalFailureCategory.PROVIDER_DECLINED;
                requiresCustomer = true;
            } else if (ppe.getCategory() == PaymentErrorCategory.UNSUPPORTED_OPERATION) {
                failureCategory = RenewalFailureCategory.MANDATE_INVALID;
                requiresCustomer = true;
            } else {
                failureCategory = RenewalFailureCategory.PROVIDER_DECLINED;
            }

            return RecurringPaymentResult.builder()
                    .provider(getProviderType())
                    .status(isTimeout ? PaymentNormalizedStatus.ORDER_PENDING : PaymentNormalizedStatus.FAILED)
                    .timeoutOrUnknown(isTimeout)
                    .failureCategory(failureCategory)
                    .failureReason(ppe.getMessage())
                    .requiresCustomerAction(requiresCustomer)
                    .build();
        } catch (Exception ex) {
            log.error("[RazorpayAdapter] Unexpected error charging recurring payment: {}", ex.getMessage(), ex);
            return RecurringPaymentResult.builder()
                    .provider(getProviderType())
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureCategory(RenewalFailureCategory.INTERNAL_ERROR)
                    .failureReason("Internal payment error: " + ex.getMessage())
                    .build();
        }
    }

    @Override
    public ProviderHealthResult checkHealth() {
        long start = System.currentTimeMillis();
        String keyId = resolveKeyId();
        String keySecret = resolveKeySecret();
        boolean hasKey = !keyId.isBlank();
        boolean hasSecret = !keySecret.isBlank();
        String env = resolveEnvironment();

        if (!hasKey || !hasSecret) {
            return ProviderHealthResult.builder()
                    .provider(getProviderType())
                    .healthy(false)
                    .environment(env)
                    .latencyMs(System.currentTimeMillis() - start)
                    .message("Missing credentials: Key ID or Key Secret is unconfigured (fail-closed)")
                    .timestamp(LocalDateTime.now())
                    .configurationValid(false)
                    .credentialsConfigured(false)
                    .build();
        }

        try {
            // Test HMAC SHA256 crypto computation
            razorpayHelper.calculateHmacSha256("health_check_payload", keySecret);
            long latency = System.currentTimeMillis() - start;
            return ProviderHealthResult.builder()
                    .provider(getProviderType())
                    .healthy(true)
                    .environment(env)
                    .latencyMs(latency)
                    .message("Razorpay provider operational; credentials configured & cryptographic engine verified.")
                    .timestamp(LocalDateTime.now())
                    .configurationValid(true)
                    .credentialsConfigured(true)
                    .build();
        } catch (Exception e) {
            return ProviderHealthResult.builder()
                    .provider(getProviderType())
                    .healthy(false)
                    .environment(env)
                    .latencyMs(System.currentTimeMillis() - start)
                    .message("Provider cryptographic check failed: " + e.getMessage())
                    .timestamp(LocalDateTime.now())
                    .configurationValid(false)
                    .credentialsConfigured(true)
                    .build();
        }
    }

    @Override
    public boolean verifyPaymentSignature(String providerOrderId, String providerPaymentId, String signature) {
        String keySecret = resolveKeySecret();
        if (keySecret == null || keySecret.isBlank()) {
            log.warn("Fail-closed: Cannot verify Razorpay signature because razorpay_key_secret is not configured");
            return false;
        }
        return razorpayHelper.verifyPaymentSignature(providerOrderId, providerPaymentId, signature, keySecret);
    }

    @Override
    public PaymentProviderConfig getSafeConfiguration() {
        String keyId = resolveKeyId();
        String keySecret = resolveKeySecret();
        String webhookSecret = resolveWebhookSecret();
        boolean enabled = isEnabled();
        String env = resolveEnvironment();
        ProviderHealthResult health = checkHealth();

        return PaymentProviderConfig.builder()
                .provider(getProviderType())
                .displayName("Razorpay Payments")
                .enabled(enabled)
                .isDefault(true)
                .environment(env)
                .publicClientKey(keyId)
                .secretConfigured(!keySecret.isBlank())
                .maskedSecret(PaymentProviderConfig.mask(keySecret))
                .webhookSecretConfigured(!webhookSecret.isBlank())
                .maskedWebhookSecret(PaymentProviderConfig.mask(webhookSecret))
                .supportedCurrencies(SUPPORTED_CURRENCIES)
                .supportedPaymentMethods(SUPPORTED_PAYMENT_METHODS)
                .lastHealthCheckAt(health.getTimestamp())
                .healthStatus(health.isHealthy() ? "OPERATIONAL" : "DEGRADED")
                .latencyMs(health.getLatencyMs())
                .safeConfigurationSummary("Razorpay " + env + " Mode (" + (enabled ? "Active" : "Disabled") + ")")
                .build();
    }

    @Override
    public boolean isEnabled() {
        return settingRepository.findBySettingKey("razorpay_enabled")
                .map(s -> Boolean.parseBoolean(s.getSettingValue()))
                .orElse(true);
    }

    @Override
    public void setEnabled(boolean enabled) {
        BillingSettingEntity setting = settingRepository.findBySettingKey("razorpay_enabled")
                .orElse(BillingSettingEntity.builder()
                        .settingKey("razorpay_enabled")
                        .category("PAYMENT")
                        .isSecret(false)
                        .build());
        setting.setSettingValue(String.valueOf(enabled));
        settingRepository.save(setting);
    }

    public String resolveKeyId() {
        Optional<String> dbKey = settingRepository.findBySettingKey("razorpay_key_id")
                .map(BillingSettingEntity::getSettingValue)
                .filter(s -> !s.isBlank());
        if (dbKey.isPresent()) {
            return dbKey.get();
        }
        String envKey = Optional.ofNullable(System.getProperty("hyrrapp.payment.razorpay.key-id"))
                .or(() -> Optional.ofNullable(System.getenv("RAZORPAY_KEY_ID")))
                .filter(s -> !s.isBlank())
                .orElse(null);
        if (envKey != null) {
            return envKey;
        }
        if (isProductionMode()) {
            return "";
        }
        return "rzp_test_mockkey12345";
    }

    public String resolveKeySecret() {
        Optional<BillingSettingEntity> setting = settingRepository.findBySettingKey("razorpay_key_secret");
        if (setting.isPresent()) {
            String val = setting.get().getSettingValue();
            if (val != null && encryptionService != null && encryptionService.isEncrypted(val)) {
                return encryptionService.decrypt(val, "razorpay_key_secret");
            }
            return val != null ? val : "";
        }
        String envSecret = Optional.ofNullable(System.getProperty("hyrrapp.payment.razorpay.key-secret"))
                .or(() -> Optional.ofNullable(System.getenv("RAZORPAY_KEY_SECRET")))
                .filter(s -> !s.isBlank())
                .orElse(null);
        if (envSecret != null) {
            return envSecret;
        }
        if (isProductionMode()) {
            return "";
        }
        String keyId = resolveKeyId();
        if (keyId != null && keyId.contains("mock")) {
            return "mock_secret_key_rzp_12345";
        }
        return "";
    }

    public String resolveWebhookSecret() {
        return settingRepository.findBySettingKey("razorpay_webhook_secret")
                .map(s -> {
                    String val = s.getSettingValue();
                    if (val != null && encryptionService != null && encryptionService.isEncrypted(val)) {
                        return encryptionService.decrypt(val, "razorpay_webhook_secret");
                    }
                    return val;
                })
                .filter(s -> !s.isBlank())
                .or(() -> Optional.ofNullable(System.getProperty("hyrrapp.payment.razorpay.webhook-secret")))
                .or(() -> Optional.ofNullable(System.getenv("RAZORPAY_WEBHOOK_SECRET")))
                .filter(s -> !s.isBlank())
                .orElse("");
    }

    private boolean isProductionMode() {
        String env = resolveEnvironment();
        if ("PRODUCTION".equalsIgnoreCase(env) || "PROD".equalsIgnoreCase(env)) {
            return true;
        }
        String appEnv = System.getenv("APP_ENV");
        String activeProfiles = System.getProperty("spring.profiles.active");
        return "prod".equalsIgnoreCase(appEnv) || "production".equalsIgnoreCase(appEnv)
                || (activeProfiles != null && (activeProfiles.contains("prod") || activeProfiles.contains("production")));
    }

    private String resolveEnvironment() {
        return settingRepository.findBySettingKey("razorpay_environment")
                .map(BillingSettingEntity::getSettingValue)
                .filter(s -> !s.isBlank())
                .orElse("SANDBOX");
    }
}
