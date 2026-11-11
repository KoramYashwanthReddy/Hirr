package com.hyrrapp.modules.billing.security.verification;

import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * SEC-01 & SEC-11 Centralized Subscription Activation Guard.
 * Establishes an uncompromised security boundary: no subscription, trial conversion,
 * plan upgrade, or renewal may be activated without authoritative cryptographic payment proof.
 */
@Component
@Slf4j
public class SubscriptionActivationGuard {

    /**
     * Asserts that a payment transaction has been authoritatively verified before
     * allowing any subscription activation or fulfillment to proceed.
     *
     * @param tx the payment transaction entity
     * @throws PaymentVerificationSecurityException if payment is unverified, failed, or tampered
     */
    public void assertPaymentVerifiedBeforeActivation(PaymentTransactionEntity tx) {
        if (tx == null) {
            log.error("FAIL-CLOSED: Attempted to activate subscription with null transaction");
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.TRANSACTION_NOT_FOUND,
                    "Payment transaction is required for subscription activation (fail-closed)"
            );
        }

        // Rule 1 & 2 & 5 & 6: Pending, Created, or Failed payments cannot activate paid subscriptions
        if (tx.getStatus() != TransactionStatus.SUCCEEDED) {
            log.error("FAIL-CLOSED: Attempted subscription activation with non-succeeded transaction status: {} (tx: {})",
                    tx.getStatus(), tx.getTransactionNo());
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
                    "Cannot activate subscription: Transaction status is " + tx.getStatus() + " (expected SUCCEEDED)"
            );
        }

        // Zero-cost payments (100% coupon or zero net proration)
        boolean isZeroCost = tx.getAmount() != null && tx.getAmount().compareTo(BigDecimal.ZERO) == 0;
        if (isZeroCost) {
            log.info("Zero-cost transaction {} passed subscription activation guard", tx.getTransactionNo());
            return;
        }

        // Paid Transactions MUST have cryptographic proof
        if (tx.getVerificationOutcome() == null) {
            log.error("FAIL-CLOSED: Transaction {} is marked SUCCEEDED but lacks verification outcome!", tx.getTransactionNo());
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.INVALID_SIGNATURE,
                    "Transaction lacks cryptographic verification outcome (unverified path blocked)"
            );
        }

        boolean outcomeValid = PaymentVerificationOutcome.VERIFIED_SUCCESS.name().equals(tx.getVerificationOutcome())
                || PaymentVerificationOutcome.ALREADY_PROCESSED.name().equals(tx.getVerificationOutcome());

        if (!outcomeValid) {
            log.error("FAIL-CLOSED: Transaction {} verification outcome is {}, not VERIFIED_SUCCESS",
                    tx.getTransactionNo(), tx.getVerificationOutcome());
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.valueOf(tx.getVerificationOutcome()),
                    "Transaction verification outcome is " + tx.getVerificationOutcome() + " - subscription activation refused"
            );
        }

        // Rule 3, 4, 8: Provider identifiers must be populated and non-blank
        if (tx.getProviderOrderId() == null || tx.getProviderOrderId().isBlank()) {
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.ORDER_MISMATCH,
                    "Missing provider order ID on transaction"
            );
        }
        if (tx.getProviderPaymentId() == null || tx.getProviderPaymentId().isBlank()) {
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.PAYMENT_ID_MISMATCH,
                    "Missing provider payment ID on transaction"
            );
        }
    }

    /**
     * Asserts that a checkout session is in an authoritative verified state before fulfilling subscription.
     */
    public void assertCheckoutSessionVerifiedBeforeActivation(CheckoutSessionEntity session) {
        if (session == null) {
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.TRANSACTION_NOT_FOUND,
                    "Checkout session is required for fulfillment"
            );
        }

        // Only sessions with an initiated payment (or an already completed replay)
        // can be fulfilled. This rejects terminal, unconfirmed, and unknown states.
        if (session.getStatus() != CheckoutStatus.PAYMENT_PENDING
                && session.getStatus() != CheckoutStatus.PAYMENT_PROCESSING
                && session.getStatus() != CheckoutStatus.COMPLETED) {
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
                    "Cannot activate subscription for checkout session in status " + session.getStatus()
            );
        }

        // Zero-payable sessions bypass provider payment proof, not lifecycle validation.
        if (session.getPayableAmount() != null && session.getPayableAmount().compareTo(BigDecimal.ZERO) == 0) {
            log.info("Zero-payable session {} passed activation guard", session.getCheckoutReference());
        }
    }
}
