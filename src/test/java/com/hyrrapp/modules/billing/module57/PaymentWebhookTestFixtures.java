package com.hyrrapp.modules.billing.module57;

import com.hyrrapp.modules.billing.checkout.CheckoutOperationType;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Reusable, deterministic test fixtures for Module 57:
 * Payment Provider Sandbox and Webhook Integration Test Suite.
 */
public final class PaymentWebhookTestFixtures {

    private PaymentWebhookTestFixtures() {}

    public static final String WEBHOOK_SECRET = "whsec_module57_test_secret_00000";
    public static final String KEY_ID         = "rzp_test_key_module57_001";
    public static final String KEY_SECRET     = "test_key_secret_module57_abc123";
    public static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 5, 1, 12, 0, 0);

    public static String buildPaymentCapturedPayload(
            String eventId, String orderId, String paymentId, long amountPaise, String currency) {
        return "{\"id\":\"" + eventId + "\",\"entity\":\"event\",\"event\":\"payment.captured\"," +
               "\"payload\":{\"payment\":{\"entity\":{\"id\":\"" + paymentId + "\"," +
               "\"entity\":\"payment\",\"amount\":" + amountPaise + ",\"currency\":\"" + currency + "\"," +
               "\"status\":\"captured\",\"order_id\":\"" + orderId + "\"}}}}";
    }

    public static String buildPaymentFailedPayload(
            String eventId, String orderId, String paymentId,
            String errorCode, String errorDescription) {
        return "{\"id\":\"" + eventId + "\",\"entity\":\"event\",\"event\":\"payment.failed\"," +
               "\"payload\":{\"payment\":{\"entity\":{\"id\":\"" + paymentId + "\"," +
               "\"entity\":\"payment\",\"status\":\"failed\",\"order_id\":\"" + orderId + "\"," +
               "\"error_code\":\"" + errorCode + "\",\"error_description\":\"" + errorDescription + "\"}}}}";
    }

    public static String buildRefundProcessedPayload(
            String eventId, String refundId, String paymentId, long amountPaise) {
        return "{\"id\":\"" + eventId + "\",\"entity\":\"event\",\"event\":\"refund.processed\"," +
               "\"payload\":{\"refund\":{\"entity\":{\"id\":\"" + refundId + "\"," +
               "\"entity\":\"refund\",\"payment_id\":\"" + paymentId + "\"," +
               "\"amount\":" + amountPaise + ",\"status\":\"processed\"}}}}";
    }

    public static String buildUnsupportedEventPayload(String eventId) {
        return "{\"id\":\"" + eventId + "\",\"entity\":\"event\",\"event\":\"subscription.halted\"}";
    }

    public static String hmac(String payload, String secret) {
        try {
            return new RazorpayHelperService().calculateHmacSha256(payload, secret);
        } catch (Exception e) {
            throw new RuntimeException("HMAC computation failed in test fixture", e);
        }
    }

    public static PaymentTransactionEntity pendingTransaction(
            Long id, String orderId, BigDecimal amount, String currency, Long subId) {
        return PaymentTransactionEntity.builder()
                .id(id)
                .transactionNo("TXN-M57-" + id)
                .billingAccountId(9000L)
                .subscriptionId(subId)
                .customerId(500L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(amount)
                .currency(currency)
                .status(TransactionStatus.PENDING)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId(orderId)
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static PaymentTransactionEntity succeededTransaction(
            Long id, String orderId, String paymentId, BigDecimal amount, String currency) {
        return PaymentTransactionEntity.builder()
                .id(id)
                .transactionNo("TXN-M57-SUCC-" + id)
                .billingAccountId(9000L)
                .customerId(500L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(amount)
                .currency(currency)
                .status(TransactionStatus.SUCCEEDED)
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId(orderId)
                .providerPaymentId(paymentId)
                .verificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name())
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static SubscriptionEntity pendingSubscription(Long id, Long billingAccountId) {
        return SubscriptionEntity.builder()
                .id(id)
                .companyId(billingAccountId)
                .planId(10L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.INCOMPLETE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(BigDecimal.valueOf(4999))
                .currency("INR")
                .startDate(BASE_TIME)
                .currentPeriodStart(BASE_TIME)
                .currentPeriodEnd(BASE_TIME.plusMonths(1))
                .autoRenew(true)
                .retryCount(0)
                .billingAccountId(billingAccountId)
                .version(0L)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .build();
    }

    public static CheckoutSessionEntity checkoutSession(
            Long id, Long subscriptionId, Long txId, String orderId) {
        return CheckoutSessionEntity.builder()
                .id(id)
                .checkoutReference("CHK-M57-" + id)
                .billingAccountId(9000L)
                .companyId(9000L)
                .operationType(CheckoutOperationType.NEW_SUBSCRIPTION)
                .subscriptionId(subscriptionId)
                .planId(10L)
                .planCode("SCALE_MONTHLY")
                .planName("Scale Monthly Plan")
                .billingInterval(BillingInterval.MONTHLY)
                .status(CheckoutStatus.PAYMENT_PENDING)
                .currency("INR")
                .baseAmount(BigDecimal.valueOf(4999))
                .discountAmount(BigDecimal.ZERO)
                .prorationAmount(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .payableAmount(BigDecimal.valueOf(4999))
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId(orderId)
                .paymentTransactionId(txId)
                .expiresAt(BASE_TIME.plusHours(1))
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .version(0L)
                .build();
    }

    public static BillingWebhookEventEntity acceptedEvent(
            String internalId, String providerEventId, String eventType, String rawPayload) {
        return BillingWebhookEventEntity.builder()
                .id(100L)
                .eventId(internalId)
                .provider(PaymentProviderType.RAZORPAY)
                .providerEventId(providerEventId)
                .eventType(eventType)
                .status(WebhookProcessingStatus.ACCEPTED)
                .signatureValid(true)
                .rawPayload(rawPayload)
                .attemptCount(0)
                .maxAttempts(5)
                .nextRetryAt(BASE_TIME)
                .createdAt(BASE_TIME)
                .updatedAt(BASE_TIME)
                .version(0L)
                .build();
    }

    public static BillingSettingEntity setting(String key, String value) {
        return BillingSettingEntity.builder()
                .settingKey(key)
                .settingValue(value)
                .category("PAYMENT")
                .isSecret(key.contains("secret"))
                .build();
    }
}
