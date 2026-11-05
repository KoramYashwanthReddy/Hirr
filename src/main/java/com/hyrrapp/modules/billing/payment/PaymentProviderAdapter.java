package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.renewal.RecurringPaymentRequest;
import com.hyrrapp.modules.billing.renewal.RecurringPaymentResult;
import com.hyrrapp.modules.billing.renewal.RenewalFailureCategory;

/**
 * Universal contract for Payment Provider Adapters in HirrApp.
 * Decouples the core subscription and billing domain from provider SDKs and third-party APIs.
 */
public interface PaymentProviderAdapter {

    /**
     * Unique identifier of this provider adapter.
     */
    PaymentProviderType getProviderType();

    /**
     * Capabilities supported by this provider.
     */
    PaymentProviderCapabilities getCapabilities();

    /**
     * Creates a payment order or checkout session with the external provider.
     * Must be called with server-authoritative pricing only.
     */
    PaymentOrderResult createPaymentOrder(PaymentOrderRequest request);

    /**
     * Queries the external provider for the current status of an order/payment.
     */
    PaymentStatusResult getPaymentStatus(String providerOrderId, String providerPaymentId);

    /**
     * Initiates a refund through the provider.
     */
    PaymentRefundResult initiateRefund(PaymentRefundRequest request);

    /**
     * Queries external provider for authoritative refund status.
     */
    default PaymentRefundResult getRefundStatus(String providerPaymentId, String providerRefundId) {
        return null;
    }

    /**
     * Executes an automated recurring charge against a stored customer token or mandate.
     */
    default RecurringPaymentResult chargeRecurring(RecurringPaymentRequest request) {
        return RecurringPaymentResult.builder()
                .provider(getProviderType())
                .status(PaymentNormalizedStatus.FAILED)
                .failureCategory(RenewalFailureCategory.INTERNAL_ERROR)
                .failureReason("Provider " + getProviderType() + " does not support recurring charges")
                .build();
    }

    /**
     * Checks operational health and credentials validity with the provider.
     */
    ProviderHealthResult checkHealth();

    /**
     * Cryptographically verifies the payment signature returned after customer checkout.
     * Strictly fail-closed if secret is missing or signature is invalid.
     */
    boolean verifyPaymentSignature(String providerOrderId, String providerPaymentId, String signature);

    /**
     * Returns safe, masked configuration details for administrative dashboards.
     */
    PaymentProviderConfig getSafeConfiguration();

    /**
     * Whether the provider is enabled by configuration.
     */
    boolean isEnabled();

    /**
     * Sets provider enabled/disabled status.
     */
    void setEnabled(boolean enabled);
}
