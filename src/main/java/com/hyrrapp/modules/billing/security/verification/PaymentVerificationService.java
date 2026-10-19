package com.hyrrapp.modules.billing.security.verification;

import org.springframework.security.core.Authentication;

/**
 * Centralized cryptographic payment verification engine.
 * Serves as the authoritative security boundary between untrusted external
 * browser callbacks / webhooks and internal subscription fulfillment.
 */
public interface PaymentVerificationService {

    /**
     * Verifies payment cryptographic signature, server-to-server consistency,
     * order matching, amount/currency precision, and tenant authorization.
     */
    PaymentVerificationResult verifyPayment(PaymentVerificationCommand command, Authentication auth);

    /**
     * Verifies provider webhook signature and payload authenticity.
     */
    PaymentVerificationResult verifyWebhookPayment(String rawPayload, String signature, String webhookSecret);

    /**
     * Verifies provider webhook signature and payload authenticity.
     */
    PaymentVerificationResult verifyWebhookSignature(String rawPayload, String signature, String webhookSecret);

    /**
     * Retrieves the authoritative verification status of a transaction by provider order ID.
     */
    PaymentVerificationResult getVerificationStatus(String providerOrderId, Authentication auth);

    /**
     * Super-Admin authorized re-verification of an unresolved or pending transaction.
     */
    PaymentVerificationResult adminReverifyPayment(Long transactionId, String reason, Authentication auth);
}
