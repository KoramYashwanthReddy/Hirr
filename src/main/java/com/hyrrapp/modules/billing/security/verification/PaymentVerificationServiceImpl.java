package com.hyrrapp.modules.billing.security.verification;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Enterprise implementation of the centralized cryptographic payment verification engine.
 * Strictly adheres to fail-closed principles, constant-time comparisons, and zero unverified bypasses.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentVerificationServiceImpl implements PaymentVerificationService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final CheckoutSessionRepository checkoutSessionRepository;
    private final PaymentProviderRegistry providerRegistry;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final RazorpayHelperService razorpayHelper;
    private final BillingAuditLogRepository auditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService billingOutboxService;

    public void setBillingTransactionalOutboxService(com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService s) {
        this.billingOutboxService = s;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.security.abuse.BillingAbuseDetectionEngine abuseDetectionEngine;

    public void setAbuseDetectionEngine(com.hyrrapp.modules.billing.security.abuse.BillingAbuseDetectionEngine e) {
        this.abuseDetectionEngine = e;
    }

    @Override
    @Transactional
    public PaymentVerificationResult verifyPayment(PaymentVerificationCommand command, Authentication auth) {
        if (command == null) {
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.TRANSACTION_NOT_FOUND,
                    "Verification command cannot be null"
            );
        }

        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        String actorEmail = actor != null ? actor.getEmail() : "SYSTEM";

        // 1. Resolve Transaction
        PaymentTransactionEntity tx = resolveTransaction(command);
        if (tx == null) {
            logAudit(actorEmail, "VERIFICATION_FAILED_TX_NOT_FOUND", "PaymentTransaction", "UNKNOWN",
                    "No payment transaction found for provider order: " + command.getProviderOrderId(), "TRANSACTION_NOT_FOUND");
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.TRANSACTION_NOT_FOUND,
                    "Transaction not found for provider order " + command.getProviderOrderId()
            );
        }

        // 2. Multi-Tenant Authorization Check (IDOR defense)
        if (auth != null) {
            billingOwnershipGuard.assertCanAccessTransaction(auth, tx);
        }

        // 2.5 Explicit Account Matching Check
        if (command.getBillingAccountId() != null && tx.getBillingAccountId() != null) {
            if (!command.getBillingAccountId().equals(tx.getBillingAccountId())) {
                log.warn("ACCOUNT_MISMATCH: Command billingAccountId {} does not match tx billingAccountId {}",
                        command.getBillingAccountId(), tx.getBillingAccountId());
                markTransactionFailed(tx, PaymentVerificationOutcome.ACCOUNT_MISMATCH,
                        "Billing account ID mismatch: expected " + tx.getBillingAccountId() + ", got " + command.getBillingAccountId(), actorEmail);
                throw new PaymentVerificationSecurityException(
                        PaymentVerificationOutcome.ACCOUNT_MISMATCH,
                        "Payment does not belong to the authenticated billing account"
                );
            }
        }

        // 3. Idempotent check: Has this transaction already succeeded?
        if (tx.getStatus() == TransactionStatus.SUCCEEDED) {
            log.info("Transaction {} already verified and succeeded. Returning idempotent verification result.", tx.getTransactionNo());
            return PaymentVerificationResult.builder()
                    .verified(true)
                    .outcome(PaymentVerificationOutcome.ALREADY_PROCESSED)
                    .transactionNo(tx.getTransactionNo())
                    .transactionId(tx.getId())
                    .billingAccountId(tx.getBillingAccountId())
                    .providerOrderId(tx.getProviderOrderId())
                    .providerPaymentId(tx.getProviderPaymentId())
                    .provider(tx.getProvider().name())
                    .expectedAmount(tx.getAmount())
                    .authoritativeAmount(tx.getAmount())
                    .currency(tx.getCurrency())
                    .normalizedStatus(PaymentNormalizedStatus.AUTHORIZED)
                    .verificationMethod(tx.getVerificationMethod() != null ? tx.getVerificationMethod() : "HMAC_SHA256_PAYMENT_SIGNATURE")
                    .verifiedAt(tx.getVerifiedAt() != null ? tx.getVerifiedAt() : LocalDateTime.now())
                    .subscriptionId(tx.getSubscriptionId())
                    .message("Payment already verified and finalized")
                    .build();
        }

        // 3.5 Lifecycle transition validation: Terminally failed, cancelled, or refunded transactions cannot be verified
        if (tx.getStatus() == TransactionStatus.FAILED
                || tx.getStatus() == TransactionStatus.REFUNDED
                || tx.getStatus() == TransactionStatus.CANCELED) {
            log.warn("INVALID_STATE_TRANSITION: Attempted to verify transaction {} in terminal status {}",
                    tx.getTransactionNo(), tx.getStatus());
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.INVALID_STATE_TRANSITION,
                    "Cannot verify transaction in terminal status: " + tx.getStatus()
            );
        }

        // 4. Resolve Provider Adapter
        PaymentProviderAdapter adapter = providerRegistry.getAdapter(tx.getProvider());
        if (adapter == null) {
            log.error("FAIL-CLOSED: Unknown or unconfigured payment provider {}", tx.getProvider());
            markTransactionFailed(tx, PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET,
                    "Unknown provider: " + tx.getProvider(), actorEmail);
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET,
                    "Unsupported payment provider: " + tx.getProvider()
            );
        }

        // 5. Fail-Closed Secret Verification Check
        if (adapter instanceof RazorpayPaymentProviderAdapter razorpayAdapter) {
            String keySecret = razorpayAdapter.resolveKeySecret();
            if (keySecret == null || keySecret.isBlank()) {
                log.error("FAIL-CLOSED: Razorpay key secret is missing or blank. Verification strictly forbidden.");
                markTransactionFailed(tx, PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET,
                        "Provider cryptographic key secret is unconfigured (fail-closed)", actorEmail);
                throw new PaymentVerificationSecurityException(
                        PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET,
                        "Provider cryptographic verification secret unconfigured"
                );
            }
        }

        // 6. Validate Provider Order ID
        if (command.getProviderOrderId() == null || command.getProviderOrderId().isBlank()
                || !command.getProviderOrderId().equals(tx.getProviderOrderId())) {
            log.warn("ORDER_MISMATCH: Command orderId '{}' does not match tx orderId '{}'",
                    command.getProviderOrderId(), tx.getProviderOrderId());
            markTransactionFailed(tx, PaymentVerificationOutcome.ORDER_MISMATCH,
                    "Provider order ID mismatch", actorEmail);
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.ORDER_MISMATCH,
                    "Provider order ID does not match expected transaction"
            );
        }

        // 7. Validate Provider Payment ID presence
        if (command.getProviderPaymentId() == null || command.getProviderPaymentId().isBlank()) {
            log.warn("PAYMENT_ID_MISMATCH: Payment ID is missing or blank");
            markTransactionFailed(tx, PaymentVerificationOutcome.PAYMENT_ID_MISMATCH,
                    "Provider payment ID is required", actorEmail);
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.PAYMENT_ID_MISMATCH,
                    "Provider payment ID cannot be blank"
            );
        }

        // 7.5 Validate that provider payment ID is not hijacked from another transaction
        if (command.getProviderPaymentId() != null && !command.getProviderPaymentId().isBlank()) {
            java.util.Optional<PaymentTransactionEntity> existingPayment = paymentTransactionRepository.findByProviderPaymentId(command.getProviderPaymentId());
            if (existingPayment.isPresent()) {
                PaymentTransactionEntity existingTx = existingPayment.get();
                if (!existingTx.getId().equals(tx.getId())) {
                    log.warn("PAYMENT_ID_MISMATCH: Provider payment ID {} is already associated with transaction {}",
                            command.getProviderPaymentId(), existingTx.getTransactionNo());
                    markTransactionFailed(tx, PaymentVerificationOutcome.PAYMENT_ID_MISMATCH,
                            "Payment ID already utilized by another transaction", actorEmail);
                    throw new PaymentVerificationSecurityException(
                            PaymentVerificationOutcome.PAYMENT_ID_MISMATCH,
                            "Provider payment ID has already been utilized by another transaction"
                    );
                }
            }
        }

        // 8. Cryptographic Signature Verification (Constant-Time)
        boolean signatureValid = adapter.verifyPaymentSignature(
                command.getProviderOrderId(),
                command.getProviderPaymentId(),
                command.getProviderSignature()
        );

        if (!signatureValid) {
            log.warn("FAIL-CLOSED: Invalid payment signature for order {} and payment {}",
                    command.getProviderOrderId(), command.getProviderPaymentId());
            markTransactionFailed(tx, PaymentVerificationOutcome.INVALID_SIGNATURE,
                    "Cryptographic HMAC signature mismatch or missing secret", actorEmail);
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.INVALID_SIGNATURE,
                    "Cryptographic signature verification failed (fail-closed)"
            );
        }

        // 9. Authoritative Amount & Currency Verification
        BigDecimal expectedAmount = tx.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (command.getExpectedAmount() != null) {
            BigDecimal clientReported = command.getExpectedAmount().setScale(2, RoundingMode.HALF_UP);
            if (clientReported.compareTo(expectedAmount) != 0) {
                log.warn("AMOUNT_MISMATCH: Client reported {} {}, expected {} {}",
                        clientReported, tx.getCurrency(), expectedAmount, tx.getCurrency());
                markTransactionFailed(tx, PaymentVerificationOutcome.AMOUNT_MISMATCH,
                        "Amount mismatch: reported " + clientReported + ", expected " + expectedAmount, actorEmail);
                throw new PaymentVerificationSecurityException(
                        PaymentVerificationOutcome.AMOUNT_MISMATCH,
                        "Payment amount mismatch detected"
                );
            }
        }

        if (command.getExpectedCurrency() != null && !command.getExpectedCurrency().isBlank()) {
            if (!command.getExpectedCurrency().equalsIgnoreCase(tx.getCurrency())) {
                log.warn("CURRENCY_MISMATCH: Expected {}, got {}", tx.getCurrency(), command.getExpectedCurrency());
                markTransactionFailed(tx, PaymentVerificationOutcome.CURRENCY_MISMATCH,
                        "Currency mismatch: expected " + tx.getCurrency() + ", got " + command.getExpectedCurrency(), actorEmail);
                throw new PaymentVerificationSecurityException(
                        PaymentVerificationOutcome.CURRENCY_MISMATCH,
                        "Payment currency mismatch detected"
                );
            }
        }

        // 9.5 Verified Provider State Check (Phase C 5.3)
        if (command.isVerifyProviderStatus()) {
            verifyTrustedProviderState(adapter, command, tx, expectedAmount, actorEmail);
        }

        // 10. Persist Verified Success State
        tx.setStatus(TransactionStatus.SUCCEEDED);
        tx.setProviderPaymentId(command.getProviderPaymentId());
        tx.setProviderSignature(command.getProviderSignature());
        tx.setVerificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name());
        tx.setVerificationMethod("HMAC_SHA256_PAYMENT_SIGNATURE");
        tx.setVerificationDiscrepancy(null);
        tx.setVerifiedAt(LocalDateTime.now());
        tx.setVerifiedBy(actorEmail);
        tx.setLastStatusCheckAt(LocalDateTime.now());
        PaymentTransactionEntity savedTx = paymentTransactionRepository.save(tx);

        if (billingOutboxService != null) {
            try {
                billingOutboxService.publishPaymentConfirmed(savedTx, actorEmail);
            } catch (Exception ex) {
                log.warn("Failed to publish payment confirmed outbox event: {}", ex.getMessage());
            }
        }

        logAudit(actorEmail, "PAYMENT_VERIFICATION_SUCCESS", "PaymentTransaction", savedTx.getId().toString(),
                "Cryptographically verified payment " + savedTx.getProviderPaymentId() + " for order " + savedTx.getProviderOrderId(), null);

        return PaymentVerificationResult.builder()
                .verified(true)
                .outcome(PaymentVerificationOutcome.VERIFIED_SUCCESS)
                .transactionNo(savedTx.getTransactionNo())
                .transactionId(savedTx.getId())
                .billingAccountId(savedTx.getBillingAccountId())
                .providerOrderId(savedTx.getProviderOrderId())
                .providerPaymentId(savedTx.getProviderPaymentId())
                .provider(savedTx.getProvider().name())
                .expectedAmount(expectedAmount)
                .authoritativeAmount(expectedAmount)
                .currency(savedTx.getCurrency())
                .normalizedStatus(PaymentNormalizedStatus.AUTHORIZED)
                .verificationMethod("HMAC_SHA256_PAYMENT_SIGNATURE")
                .verifiedAt(savedTx.getVerifiedAt())
                .subscriptionId(savedTx.getSubscriptionId())
                .message("Payment cryptographically verified successfully")
                .build();
    }

    @Override
    public PaymentVerificationResult verifyWebhookSignature(String rawPayload, String signature, String webhookSecret) {
        if (rawPayload == null || signature == null || webhookSecret == null || webhookSecret.isBlank()) {
            return PaymentVerificationResult.builder()
                    .verified(false)
                    .outcome(PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET)
                    .discrepancyReason("Webhook payload, signature, or secret is missing (fail-closed)")
                    .build();
        }

        boolean valid = razorpayHelper.verifyWebhookSignature(rawPayload, signature, webhookSecret);
        if (!valid) {
            return PaymentVerificationResult.builder()
                    .verified(false)
                    .outcome(PaymentVerificationOutcome.INVALID_SIGNATURE)
                    .discrepancyReason("Webhook HMAC SHA256 signature mismatch")
                    .build();
        }

        return PaymentVerificationResult.builder()
                .verified(true)
                .outcome(PaymentVerificationOutcome.VERIFIED_SUCCESS)
                .verificationMethod("HMAC_SHA256_WEBHOOK")
                .verifiedAt(LocalDateTime.now())
                .message("Webhook signature verified")
                .build();
    }

    @Override
    public PaymentVerificationResult verifyWebhookPayment(String rawPayload, String signature, String webhookSecret) {
        return verifyWebhookSignature(rawPayload, signature, webhookSecret);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentVerificationResult getVerificationStatus(String providerOrderId, Authentication auth) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findByProviderOrderId(providerOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found for provider order: " + providerOrderId));

        if (auth != null) {
            billingOwnershipGuard.assertCanAccessTransaction(auth, tx);
        }

        PaymentVerificationOutcome outcome = tx.getVerificationOutcome() != null
                ? PaymentVerificationOutcome.valueOf(tx.getVerificationOutcome())
                : (tx.getStatus() == TransactionStatus.SUCCEEDED ? PaymentVerificationOutcome.VERIFIED_SUCCESS : PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED);

        return PaymentVerificationResult.builder()
                .verified(tx.getStatus() == TransactionStatus.SUCCEEDED)
                .outcome(outcome)
                .transactionNo(tx.getTransactionNo())
                .transactionId(tx.getId())
                .billingAccountId(tx.getBillingAccountId())
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(tx.getProviderPaymentId())
                .provider(tx.getProvider().name())
                .expectedAmount(tx.getAmount())
                .authoritativeAmount(tx.getAmount())
                .currency(tx.getCurrency())
                .normalizedStatus(PaymentNormalizedStatus.fromTransactionStatus(tx.getStatus()))
                .verificationMethod(tx.getVerificationMethod())
                .verifiedAt(tx.getVerifiedAt())
                .discrepancyReason(tx.getVerificationDiscrepancy())
                .subscriptionId(tx.getSubscriptionId())
                .build();
    }

    @Override
    @Transactional
    public PaymentVerificationResult adminReverifyPayment(Long transactionId, String reason, Authentication auth) {
        billingOwnershipGuard.assertSuperAdmin(auth);
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));

        PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                .transactionNo(tx.getTransactionNo())
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(tx.getProviderPaymentId())
                .providerSignature(tx.getProviderSignature())
                .expectedAmount(tx.getAmount())
                .expectedCurrency(tx.getCurrency())
                .adminOverride(true)
                .auditReason(reason)
                .build();

        return verifyPayment(cmd, auth);
    }

    private PaymentTransactionEntity resolveTransaction(PaymentVerificationCommand cmd) {
        if (cmd.getProviderOrderId() != null && !cmd.getProviderOrderId().isBlank()) {
            var byOrder = paymentTransactionRepository.findByProviderOrderIdForUpdate(cmd.getProviderOrderId());
            if (byOrder.isPresent()) {
                return byOrder.get();
            }
            return paymentTransactionRepository.findByProviderOrderId(cmd.getProviderOrderId()).orElse(null);
        }
        if (cmd.getTransactionNo() != null && !cmd.getTransactionNo().isBlank()) {
            var byNo = paymentTransactionRepository.findByTransactionNo(cmd.getTransactionNo());
            if (byNo.isPresent()) {
                return byNo.get();
            }
        }
        if (cmd.getCheckoutReference() != null && !cmd.getCheckoutReference().isBlank()) {
            var session = checkoutSessionRepository.findByCheckoutReference(cmd.getCheckoutReference());
            if (session.isPresent() && session.get().getPaymentTransactionId() != null) {
                return paymentTransactionRepository.findByIdForUpdate(session.get().getPaymentTransactionId())
                        .orElseGet(() -> paymentTransactionRepository.findById(session.get().getPaymentTransactionId()).orElse(null));
            }
        }
        return null;
    }

    private void verifyTrustedProviderState(PaymentProviderAdapter adapter,
                                            PaymentVerificationCommand command,
                                            PaymentTransactionEntity tx,
                                            BigDecimal expectedAmount,
                                            String actorEmail) {
        PaymentStatusResult statusResult;
        try {
            statusResult = adapter.getPaymentStatus(command.getProviderOrderId(), command.getProviderPaymentId());
        } catch (Exception ex) {
            log.warn("PROVIDER_UNAVAILABLE during provider state check for payment {}: {}",
                    command.getProviderPaymentId(), ex.getMessage());
            markTransactionFailed(tx, PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
                    "Provider inquiry failed: " + ex.getMessage(), actorEmail);
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
                    "Unable to verify payment with provider: " + ex.getMessage()
            );
        }

        if (statusResult == null || statusResult.getStatus() == null) {
            log.warn("PROVIDER_STATUS_UNRESOLVED: Provider returned null status for payment {}", command.getProviderPaymentId());
            markTransactionFailed(tx, PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
                    "Provider returned null or empty status", actorEmail);
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
                    "Provider returned unresolved payment status"
            );
        }

        // Only captured/succeeded status is considered paid. Authorized alone or pending does not grant benefits
        if (statusResult.getStatus() != PaymentNormalizedStatus.SUCCEEDED) {
            log.warn("PROVIDER_STATUS_UNRESOLVED: Provider payment status is {} (not SUCCEEDED/captured)", statusResult.getStatus());
            tx.setStatus(TransactionStatus.PENDING);
            tx.setVerificationOutcome(PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED.name());
            tx.setVerificationDiscrepancy("Provider payment status is " + statusResult.getStatus() + " (not captured)");
            paymentTransactionRepository.save(tx);
            throw new PaymentVerificationSecurityException(
                    PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
                    "Payment has not been captured by provider (status: " + statusResult.getStatus() + ")"
            );
        }

        // Verify provider-reported amount
        if (statusResult.getAmount() != null) {
            BigDecimal providerAmount = statusResult.getAmount().setScale(2, RoundingMode.HALF_UP);
            if (providerAmount.compareTo(expectedAmount) != 0) {
                log.warn("AMOUNT_MISMATCH: Provider reported {} {}, expected {} {}",
                        providerAmount, statusResult.getCurrency(), expectedAmount, tx.getCurrency());
                markTransactionFailed(tx, PaymentVerificationOutcome.AMOUNT_MISMATCH,
                        "Provider reported amount mismatch: " + providerAmount + " vs expected " + expectedAmount, actorEmail);
                throw new PaymentVerificationSecurityException(
                        PaymentVerificationOutcome.AMOUNT_MISMATCH,
                        "Provider payment amount mismatch detected"
                );
            }
        }

        // Verify provider-reported currency
        if (statusResult.getCurrency() != null && !statusResult.getCurrency().isBlank()) {
            if (!statusResult.getCurrency().equalsIgnoreCase(tx.getCurrency())) {
                log.warn("CURRENCY_MISMATCH: Provider reported currency {}, expected {}",
                        statusResult.getCurrency(), tx.getCurrency());
                markTransactionFailed(tx, PaymentVerificationOutcome.CURRENCY_MISMATCH,
                        "Provider reported currency mismatch: " + statusResult.getCurrency() + " vs expected " + tx.getCurrency(), actorEmail);
                throw new PaymentVerificationSecurityException(
                        PaymentVerificationOutcome.CURRENCY_MISMATCH,
                        "Provider payment currency mismatch detected"
                );
            }
        }
    }

    private void markTransactionFailed(PaymentTransactionEntity tx, PaymentVerificationOutcome outcome,
                                       String reason, String actorEmail) {
        tx.setStatus(TransactionStatus.FAILED);
        tx.setFailureCode(outcome.name());
        tx.setFailureReason(reason);
        tx.setVerificationOutcome(outcome.name());
        tx.setVerificationDiscrepancy(reason);
        tx.setLastStatusCheckAt(LocalDateTime.now());
        paymentTransactionRepository.save(tx);

        if (billingOutboxService != null) {
            try {
                billingOutboxService.publishPaymentFailed(tx, reason, actorEmail);
            } catch (Exception ex) {
                log.warn("Failed to publish payment failed outbox event: {}", ex.getMessage());
            }
        }

        if (abuseDetectionEngine != null) {
            try {
                if (outcome == PaymentVerificationOutcome.AMOUNT_MISMATCH || outcome == PaymentVerificationOutcome.CURRENCY_MISMATCH) {
                    abuseDetectionEngine.recordAmountOrCurrencyMismatch(
                            tx.getCustomerId() != null ? String.valueOf(tx.getCustomerId()) : null,
                            "0.0.0.0",
                            tx.getBillingAccountId() != null ? String.valueOf(tx.getBillingAccountId()) : null,
                            tx.getProviderOrderId(),
                            reason
                    );
                } else if (outcome == PaymentVerificationOutcome.INVALID_SIGNATURE
                        || outcome == PaymentVerificationOutcome.ORDER_MISMATCH
                        || outcome == PaymentVerificationOutcome.PAYMENT_ID_MISMATCH
                        || outcome == PaymentVerificationOutcome.ACCOUNT_MISMATCH) {
                    abuseDetectionEngine.recordPaymentVerificationFailure(
                            tx.getCustomerId() != null ? String.valueOf(tx.getCustomerId()) : null,
                            "0.0.0.0",
                            tx.getBillingAccountId() != null ? String.valueOf(tx.getBillingAccountId()) : null,
                            tx.getProviderPaymentId(),
                            tx.getProviderOrderId(),
                            reason
                    );
                }
            } catch (Exception ex) {
                log.warn("Failed recording verification failure with abuse engine: {}", ex.getMessage());
            }
        }

        logAudit(actorEmail, "PAYMENT_VERIFICATION_FAILED", "PaymentTransaction", tx.getId().toString(),
                "Payment verification failed: " + outcome.name() + " (" + reason + ")", "FAIL_CLOSED");
    }

    private void logAudit(String actorEmail, String action, String targetEntity, String targetEntityId, String summary, String reason) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .actorEmail(actorEmail != null ? actorEmail : "SYSTEM")
                    .actorRole("SYSTEM")
                    .action(action)
                    .targetEntity(targetEntity)
                    .targetEntityId(targetEntityId)
                    .safeSummary(summary)
                    .reason(reason)
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Failed to persist billing audit log: {}", ex.getMessage());
        }
    }
}
