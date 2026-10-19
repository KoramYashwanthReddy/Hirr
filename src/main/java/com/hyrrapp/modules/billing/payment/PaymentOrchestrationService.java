package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Core orchestration service for payment order creation, verification, transaction persistence,
 * and subscription lifecycle synchronization.
 */
public interface PaymentOrchestrationService {

    /**
     * Authoritatively creates a checkout payment order with server-calculated pricing and provider integration.
     */
    CheckoutOrderResponse createCheckoutOrder(CheckoutOrderRequest request, Authentication auth);

    /**
     * Cryptographically verifies third-party payment proof and activates subscription entitlements.
     * Strictly fail-closed.
     */
    PaymentVerificationResponse verifyAndActivatePayment(PaymentVerificationRequest request, Authentication auth);

    /**
     * Retrieves customer payment and subscription status with strict tenant isolation.
     */
    CustomerPaymentStatusDto getCustomerPaymentStatus(Long transactionId, Authentication auth);

    /**
     * Retries an eligible failed or expired checkout transaction.
     */
    CheckoutOrderResponse retryCheckout(Long transactionId, Authentication auth);

    /**
     * Lists safe administrative provider configurations.
     */
    List<PaymentProviderConfig> getAdminProviderConfigs();

    /**
     * Performs an operational health check on the specified payment provider.
     */
    ProviderHealthResult checkProviderHealth(PaymentProviderType provider);

    /**
     * Enables or disables a payment provider.
     */
    void setProviderEnabled(PaymentProviderType provider, boolean enabled, String actorEmail);

    /**
     * Sets the default active payment provider.
     */
    void setDefaultProvider(PaymentProviderType provider, String actorEmail);

    /**
     * Performs a controlled status refresh of a transaction against the external provider.
     */
    PaymentStatusResult refreshTransactionStatus(Long transactionId, String actorEmail);
}
