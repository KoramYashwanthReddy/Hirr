package com.hyrrapp.modules.billing.webhook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.observability.logging.BillingSensitiveDataRedactor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class WebhookEventProcessingServiceImpl implements WebhookEventProcessingService {

    private final BillingWebhookEventRepository webhookEventRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final CheckoutSessionRepository checkoutSessionRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionActivationGuard subscriptionActivationGuard;
    private final SuperAdminBillingService superAdminBillingService;
    private final RefundRepository refundRepository;
    private final BillingAuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.InvoiceRepository invoiceRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.payment.service.PaymentAllocationService paymentAllocationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.ledger.service.FinancialLedgerPostingService financialLedgerPostingService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.refund.RefundOrchestrationService refundOrchestrationService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.hyrrapp.modules.billing.renewal.SubscriptionRenewalService subscriptionRenewalService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationService subscriptionReconciliationService;

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private WebhookEventProcessingService processingServiceProxy;

    public void setSubscriptionReconciliationService(com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationService subscriptionReconciliationService) {
        this.subscriptionReconciliationService = subscriptionReconciliationService;
    }

    public void setEntitlementProvisioningService(com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService) {
        this.entitlementProvisioningService = entitlementProvisioningService;
    }

    public void setRefundOrchestrationService(com.hyrrapp.modules.billing.refund.RefundOrchestrationService refundOrchestrationService) {
        this.refundOrchestrationService = refundOrchestrationService;
    }

    @Override
    public BillingWebhookEventEntity processEvent(String eventId) {
        try {
            return processingServiceProxy != null
                    ? processingServiceProxy.processEventInTransaction(eventId)
                    : processEventInTransaction(eventId);
        } catch (NonRetryableWebhookException ex) {
            log.warn("Non-retryable error during webhook processing for event {}: {}", eventId, ex.getMessage());
            return processingServiceProxy != null
                    ? processingServiceProxy.recordProcessingFailure(eventId, ex.getCategory(), safeFailureReason(ex), false)
                    : recordProcessingFailure(eventId, ex.getCategory(), safeFailureReason(ex), false);
        } catch (Exception ex) {
            log.error("Transient error processing webhook event {}: {}", eventId, ex.getMessage(), ex);
            return processingServiceProxy != null
                    ? processingServiceProxy.recordProcessingFailure(eventId, "TRANSIENT_PROCESSING_ERROR", safeFailureReason(ex), true)
                    : recordProcessingFailure(eventId, "TRANSIENT_PROCESSING_ERROR", safeFailureReason(ex), true);
        }
    }

    @Override
    @Transactional
    public BillingWebhookEventEntity processEventInTransaction(String eventId) {
        BillingWebhookEventEntity event = webhookEventRepository.findByEventIdForUpdate(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found: " + eventId));
        LocalDateTime now = LocalDateTime.now();

        // A scheduler can select the same row on multiple instances. Recheck the
        // state after acquiring the row lock so a waiter cannot bypass backoff or
        // replay terminal/reconciliation work automatically.
        if (event.getStatus() == WebhookProcessingStatus.PROCESSED
                || event.getStatus() == WebhookProcessingStatus.FAILED
                || event.getStatus() == WebhookProcessingStatus.DEAD_LETTERED
                || event.getStatus() == WebhookProcessingStatus.IGNORED_UNSUPPORTED
                || event.getStatus() == WebhookProcessingStatus.RECONCILIATION_REQUIRED) {
            log.info("Webhook event {} is terminal or awaiting manual reconciliation ({}); skipping execution.",
                    eventId, event.getStatus());
            return event;
        }
        if (event.getStatus() == WebhookProcessingStatus.RETRY_SCHEDULED
                && event.getNextRetryAt() != null && event.getNextRetryAt().isAfter(now)) {
            return event;
        }
        if (event.getStatus() == WebhookProcessingStatus.PROCESSING
                && event.getLastAttemptAt() != null && event.getLastAttemptAt().isAfter(now.minusMinutes(5))) {
            return event;
        }
        if (event.getStatus() != WebhookProcessingStatus.ACCEPTED
                && event.getStatus() != WebhookProcessingStatus.RETRY_SCHEDULED
                && event.getStatus() != WebhookProcessingStatus.PROCESSING) {
            log.warn("Webhook event {} has unsupported dispatch state {}; leaving unchanged", eventId, event.getStatus());
            return event;
        }

        // Atomically claim processing
        event.setStatus(WebhookProcessingStatus.PROCESSING);
        event.setLastAttemptAt(now);
        event.setAttemptCount(event.getAttemptCount() + 1);
        event = webhookEventRepository.saveAndFlush(event);

        JsonNode root;
        try {
            root = objectMapper.readTree(event.getRawPayload());
        } catch (Exception ex) {
            throw new NonRetryableWebhookException("MALFORMED_PAYLOAD", "Webhook payload could not be parsed");
        }
        String eventType = event.getEventType();

        switch (eventType) {
            case "payment.captured", "order.paid" -> handlePaymentCaptured(event, root);
            case "payment.failed" -> handlePaymentFailed(event, root);
            case "refund.processed", "refund.succeeded", "refund.created" -> handleRefundProcessed(event, root);
            case "refund.failed" -> handleRefundFailed(event, root);
            case "subscription.charged", "subscription.renewed" -> handleSubscriptionCharged(event, root);
            case "subscription.updated" -> handleSubscriptionUpdated(event, root);
            case "subscription.cancelled" -> handleSubscriptionCancelled(event, root);
            case "subscription.completed", "subscription.expired" -> handleSubscriptionExpired(event, root);
            case "dispute.created", "dispute.won", "dispute.lost" -> handleDisputeEvent(event, root);
            case "invoice.paid" -> handleInvoicePaid(event, root);
            default -> {
                log.info("Ignoring unsupported or non-financial webhook event: {}", eventType);
                event.setStatus(WebhookProcessingStatus.IGNORED_UNSUPPORTED);
                event.setFailureCategory("UNSUPPORTED_EVENT_TYPE");
                event.setFailureReason("Event type not subscribed for billing side effects");
                event.setProcessedAt(LocalDateTime.now());
            }
        }

        if (event.getStatus() == WebhookProcessingStatus.PROCESSING) {
            event.setStatus(WebhookProcessingStatus.PROCESSED);
            event.setProcessedAt(LocalDateTime.now());
            event.setFailureCategory(null);
            event.setFailureReason(null);
        }

        return webhookEventRepository.saveAndFlush(event);
    }

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public BillingWebhookEventEntity recordProcessingFailure(String eventId, String category, String safeReason, boolean retryable) {
        BillingWebhookEventEntity event = webhookEventRepository.findByEventIdForUpdate(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found: " + eventId));
        if (event.getStatus() == WebhookProcessingStatus.PROCESSED
                || event.getStatus() == WebhookProcessingStatus.FAILED
                || event.getStatus() == WebhookProcessingStatus.DEAD_LETTERED
                || event.getStatus() == WebhookProcessingStatus.RECONCILIATION_REQUIRED) {
            return event;
        }

        LocalDateTime failureRecordedAt = LocalDateTime.now();
        boolean attemptWasAlreadyCountedWithoutTransactionRollback =
                event.getStatus() == WebhookProcessingStatus.PROCESSING
                        && event.getLastAttemptAt() != null
                        && event.getLastAttemptAt().isAfter(failureRecordedAt.minusMinutes(5));
        if (!attemptWasAlreadyCountedWithoutTransactionRollback) {
            event.setAttemptCount(event.getAttemptCount() + 1);
        }
        event.setLastAttemptAt(failureRecordedAt);
        if (retryable) {
            scheduleRetryOrDeadLetter(event, new RuntimeException(safeReason));
        } else {
            event.setStatus(WebhookProcessingStatus.FAILED);
            event.setFailureCategory(category);
            event.setFailureReason(safeReason);
            event.setProcessedAt(LocalDateTime.now());
        }
        return webhookEventRepository.saveAndFlush(event);
    }

    @Override
    public BillingWebhookEventEntity processEventAfterCommit(String eventId) {
        return processEvent(eventId);
    }

    private void handlePaymentCaptured(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode paymentEntity = extractPaymentEntity(root);
        if (paymentEntity == null) {
            throw new NonRetryableWebhookException("MALFORMED_PAYLOAD", "Missing payment entity in payload");
        }

        String providerPaymentId = paymentEntity.path("id").asText(null);
        String providerOrderId = paymentEntity.path("order_id").asText(null);
        long amountPaise = paymentEntity.path("amount").asLong(0);
        String currency = paymentEntity.path("currency").asText(null);

        if (!StringUtils.hasText(providerPaymentId)) {
            throw new NonRetryableWebhookException("MISSING_PAYMENT_ID", "Captured payment webhook is missing the provider payment ID");
        }
        if (amountPaise <= 0 || !StringUtils.hasText(currency)) {
            throw new NonRetryableWebhookException("INCOMPLETE_CAPTURE_EVIDENCE",
                    "Captured payment webhook must include a positive amount and currency");
        }

        event.setProviderPaymentId(providerPaymentId);
        event.setProviderOrderId(providerOrderId);

        if (!StringUtils.hasText(providerOrderId) && !StringUtils.hasText(providerPaymentId)) {
            throw new NonRetryableWebhookException("MISSING_IDENTIFIERS", "Provider payment and order identifiers missing");
        }

        BigDecimal webhookAmount = BigDecimal.valueOf(amountPaise).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        // Find internal transaction
        Optional<PaymentTransactionEntity> txOpt = Optional.empty();
        if (StringUtils.hasText(providerOrderId)) {
            txOpt = paymentTransactionRepository.findByProviderAndProviderOrderIdForUpdate(event.getProvider(), providerOrderId);
        }
        if (txOpt.isEmpty() && StringUtils.hasText(providerPaymentId)) {
            txOpt = paymentTransactionRepository.findByProviderAndProviderPaymentIdForUpdate(event.getProvider(), providerPaymentId);
        }

        // Check if checkout session exists
        Optional<CheckoutSessionEntity> checkoutOpt = Optional.empty();
        if (StringUtils.hasText(providerOrderId)) {
            checkoutOpt = checkoutSessionRepository.findByProviderOrderId(providerOrderId);
        }

        if (txOpt.isEmpty() && checkoutOpt.isEmpty()) {
            throw new NonRetryableWebhookException("TRANSACTION_NOT_FOUND",
                    "No payment transaction or checkout session found for order " + providerOrderId + " / payment " + providerPaymentId);
        }

        PaymentTransactionEntity tx;
        if (txOpt.isPresent()) {
            tx = txOpt.get();
        } else {
            // Resolve from checkout session
            CheckoutSessionEntity session = checkoutOpt.get();
            if (session.getPaymentTransactionId() != null) {
                tx = paymentTransactionRepository.findById(session.getPaymentTransactionId())
                        .orElseThrow(() -> new NonRetryableWebhookException("TRANSACTION_NOT_FOUND", "Transaction missing for session"));
            } else {
                throw new NonRetryableWebhookException("TRANSACTION_NOT_FOUND", "No payment transaction linked to session " + session.getCheckoutReference());
            }
        }

        if (event.getProvider() != tx.getProvider()) {
            throw new NonRetryableWebhookException("PROVIDER_MISMATCH", "Webhook provider does not match the provider transaction");
        }
        if (StringUtils.hasText(providerOrderId)
                && !providerOrderId.equals(tx.getProviderOrderId())) {
            throw new NonRetryableWebhookException("ORDER_MISMATCH",
                    "Webhook provider order ID does not match the resolved payment transaction");
        }
        if (StringUtils.hasText(tx.getProviderPaymentId()) && !tx.getProviderPaymentId().equals(providerPaymentId)) {
            throw new NonRetryableWebhookException("PAYMENT_ID_MISMATCH", "Webhook payment ID does not match the provider transaction");
        }

        event.setPaymentTransactionId(tx.getId());
        event.setBillingAccountId(tx.getBillingAccountId());

        // Stale event check: If transaction was cancelled or refunded, do not revive
        if (tx.getStatus() == TransactionStatus.REFUNDED) {
            log.warn("Transaction {} is REFUNDED. Rejecting payment.captured reversal.", tx.getTransactionNo());
            event.setStatus(WebhookProcessingStatus.PROCESSED);
            return;
        }

        // Invariant 1: Exact Authoritative Amount Check
        if (tx.getAmount().compareTo(webhookAmount) != 0) {
            throw new NonRetryableWebhookException("AMOUNT_MISMATCH",
                    "Authoritative amount mismatch: expected " + tx.getAmount() + " " + tx.getCurrency() + " but webhook reported " + webhookAmount + " " + currency);
        }

        // Invariant 2: Exact Authoritative Currency Check
        if (!tx.getCurrency().equalsIgnoreCase(currency)) {
            throw new NonRetryableWebhookException("CURRENCY_MISMATCH",
                    "Authoritative currency mismatch: expected " + tx.getCurrency() + " but webhook reported " + currency);
        }

        // Invariant 3: Tenant Isolation Checks
        if (checkoutOpt.isPresent()) {
            CheckoutSessionEntity session = checkoutOpt.get();
            if (session.getProvider() != null && session.getProvider() != event.getProvider()) {
                throw new NonRetryableWebhookException("PROVIDER_MISMATCH",
                        "Checkout session provider does not match the payment webhook provider");
            }
            if (StringUtils.hasText(session.getProviderOrderId())
                    && !session.getProviderOrderId().equals(providerOrderId)) {
                throw new NonRetryableWebhookException("ORDER_MISMATCH",
                        "Webhook provider order ID does not match the checkout session");
            }
            if (session.getPaymentTransactionId() != null
                    && !session.getPaymentTransactionId().equals(tx.getId())) {
                throw new NonRetryableWebhookException("TRANSACTION_MISMATCH",
                        "Checkout session is linked to a different payment transaction");
            }
            if (session.getPayableAmount() != null && tx.getAmount() != null
                    && session.getPayableAmount().compareTo(tx.getAmount()) != 0) {
                throw new NonRetryableWebhookException("AMOUNT_MISMATCH",
                        "Checkout session payable amount does not match its payment transaction");
            }
            if (StringUtils.hasText(session.getCurrency()) && StringUtils.hasText(tx.getCurrency())
                    && !session.getCurrency().equalsIgnoreCase(tx.getCurrency())) {
                throw new NonRetryableWebhookException("CURRENCY_MISMATCH",
                        "Checkout session currency does not match its payment transaction");
            }
            if (session.getSubscriptionId() != null && tx.getSubscriptionId() != null
                    && !session.getSubscriptionId().equals(tx.getSubscriptionId())) {
                throw new NonRetryableWebhookException("SUBSCRIPTION_MISMATCH",
                        "Checkout session is linked to a different subscription than its payment transaction");
            }
            if (tx.getBillingAccountId() != null && session.getBillingAccountId() != null
                    && !tx.getBillingAccountId().equals(session.getBillingAccountId())) {
                throw new NonRetryableWebhookException("CROSS_TENANT_MISMATCH",
                        "Cross-tenant mismatch: Transaction billing account " + tx.getBillingAccountId()
                                + " does not match checkout session billing account " + session.getBillingAccountId());
            }
        }
        if (tx.getSubscriptionId() != null) {
            Optional<SubscriptionEntity> linkedSubOpt = subscriptionRepository.findById(tx.getSubscriptionId());
            if (linkedSubOpt.isPresent()) {
                SubscriptionEntity linkedSub = linkedSubOpt.get();
                if (tx.getBillingAccountId() != null && linkedSub.getBillingAccountId() != null
                        && !tx.getBillingAccountId().equals(linkedSub.getBillingAccountId())) {
                    throw new NonRetryableWebhookException("CROSS_TENANT_MISMATCH",
                            "Cross-tenant mismatch: Transaction billing account " + tx.getBillingAccountId()
                                    + " does not match subscription billing account " + linkedSub.getBillingAccountId());
                }
            }
        }

        // Settlement can be replayed after a partial prior attempt. Continue through
        // fulfillment and financial posting so manual/retry recovery can complete
        // missing side effects without changing the already verified payment.
        boolean alreadySettled = tx.getStatus() == TransactionStatus.SUCCEEDED;
        if (!alreadySettled) {
            tx.setStatus(TransactionStatus.SUCCEEDED);
            tx.setProviderPaymentId(providerPaymentId);
            tx.setVerificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name());
            tx.setVerificationMethod("WEBHOOK_HMAC_SHA256");
            tx.setVerifiedAt(LocalDateTime.now());
            tx.setVerifiedBy("webhook-" + event.getProvider().name().toLowerCase());
            tx = paymentTransactionRepository.save(tx);
        }

        confirmCapturedRenewal(tx, event);

        // Reconcile and fulfill subscription via CheckoutSession if present
        if (checkoutOpt.isPresent()) {
            CheckoutSessionEntity session = checkoutOpt.get();
            // Record a verified provider capture as paid, but never let a late capture
            // revive a cancelled, expired, or otherwise ineligible checkout.
            try {
                subscriptionActivationGuard.assertCheckoutSessionVerifiedBeforeActivation(session);
            } catch (com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException ex) {
                markReconciliationRequired(event, "CAPTURED_CHECKOUT_NOT_ELIGIBLE",
                        "Provider captured payment for a checkout that cannot be activated; manual financial reconciliation is required");
                return;
            }
            subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx);

            if (session.getStatus() != CheckoutStatus.COMPLETED) {
                session.setStatus(CheckoutStatus.COMPLETED);
                session.setCompletedAt(LocalDateTime.now());
                session.setPaymentTransactionId(tx.getId());
            }
            if (session.getSubscriptionId() != null) {
                SubscriptionEntity sub = subscriptionRepository.findById(session.getSubscriptionId()).orElse(null);
                if (sub == null) {
                    markReconciliationRequired(event, "CAPTURED_SUBSCRIPTION_MISSING",
                            "Provider captured payment but the checkout subscription no longer exists");
                } else {
                    if (session.getBillingAccountId() != null && !session.getBillingAccountId().equals(sub.getBillingAccountId())) {
                        throw new NonRetryableWebhookException("CROSS_TENANT_MISMATCH",
                                "Checkout session billing account does not match its subscription");
                    }
                    sub.setStatus(SubscriptionStatus.ACTIVE);
                    subscriptionRepository.save(sub);
                    provisionWebhookEntitlements(sub, event);
                    log.info("Subscription {} activation reconciled from webhook", sub.getId());
                }
            }
            checkoutSessionRepository.save(session);
        } else if (tx.getSubscriptionId() != null
                && tx.getTransactionType() != com.hyrrapp.modules.billing.entity.TransactionType.SUBSCRIPTION_RENEWAL) {
            SubscriptionEntity sub = subscriptionRepository.findById(tx.getSubscriptionId()).orElse(null);
            if (sub == null) {
                markReconciliationRequired(event, "CAPTURED_SUBSCRIPTION_MISSING",
                        "Provider captured payment but the linked subscription no longer exists");
            } else {
                subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx);
                sub.setStatus(SubscriptionStatus.ACTIVE);
                subscriptionRepository.save(sub);
                provisionWebhookEntitlements(sub, event);
                log.info("Subscription {} activation reconciled from webhook", sub.getId());
            }
        }

        // Generate authoritative invoice upon webhook confirmation if missing
        com.hyrrapp.modules.billing.entity.InvoiceEntity invoice = null;
        if (invoiceRepository != null && superAdminBillingService != null) {
            try {
                invoice = invoiceRepository.findByTransactionId(tx.getId()).orElse(null);
                if (invoice == null) {
                    invoice = superAdminBillingService.generateInvoice(tx);
                }
            } catch (Exception ex) {
                log.warn("Invoice generation deferred or failed in webhook: {}", ex.getMessage());
                markReconciliationRequired(event, "CAPTURED_INVOICE_FAILED",
                        "Verified payment requires invoice generation; automatic fulfillment needs reconciliation");
            }
        } else {
            markReconciliationRequired(event, "CAPTURED_INVOICE_SERVICE_UNAVAILABLE",
                    "Verified payment requires invoice generation, but the invoice service is unavailable");
        }

        // Allocate payment to invoice and record ledger movement
        if (paymentAllocationService != null && invoice != null) {
            try {
                paymentAllocationService.allocatePayment(
                        tx.getId(),
                        invoice.getId(),
                        tx.getAmount(),
                        "ALC-WH-" + event.getEventId(),
                        "webhook-" + event.getProvider().name().toLowerCase()
                );
            } catch (Exception ex) {
                log.warn("Payment allocation failed in webhook {}: {}", event.getEventId(), ex.getMessage());
                markReconciliationRequired(event, "CAPTURED_PAYMENT_ALLOCATION_FAILED",
                        "Verified payment could not be allocated to its invoice; reconciliation is required");
            }
        } else if (financialLedgerPostingService != null && tx.getBillingAccountId() != null) {
            try {
                financialLedgerPostingService.recordPaymentReceived(tx, "PAY-WH-" + event.getEventId(), "webhook-system");
                if (invoice != null) {
                    financialLedgerPostingService.recordInvoiceSettled(invoice, "INV-WH-" + event.getEventId(), "webhook-system");
                } else {
                    markReconciliationRequired(event, "CAPTURED_INVOICE_NOT_POSTED",
                            "Payment ledger entry was recorded, but the invoice settlement could not be posted");
                }
            } catch (Exception ex) {
                log.warn("Financial ledger posting failed in webhook {}: {}", event.getEventId(), ex.getMessage());
                markReconciliationRequired(event, "CAPTURED_LEDGER_POSTING_FAILED",
                        "Verified payment could not be posted to the financial ledger; reconciliation is required");
            }
        } else {
            markReconciliationRequired(event, "CAPTURED_FINANCIAL_POSTING_UNAVAILABLE",
                    "Verified payment has no available allocation or financial-ledger posting service");
        }

        logAudit("webhook-system", alreadySettled ? "WEBHOOK_PAYMENT_RECONCILED" : "WEBHOOK_PAYMENT_VERIFIED",
                "PaymentTransaction", tx.getId().toString(),
                "Payment " + providerPaymentId + " verified and webhook side effects evaluated", null);
    }

    private void provisionWebhookEntitlements(SubscriptionEntity subscription, BillingWebhookEventEntity event) {
        if (entitlementProvisioningService == null) {
            markReconciliationRequired(event, "CAPTURED_ENTITLEMENT_SERVICE_UNAVAILABLE",
                    "Verified payment requires subscription entitlement provisioning");
            return;
        }
        try {
            entitlementProvisioningService.onSubscriptionActivated(subscription, event.getEventId());
        } catch (Exception ex) {
            log.warn("Entitlement provisioning failed for webhook event {}: {}", event.getEventId(), ex.getMessage());
            markReconciliationRequired(event, "CAPTURED_ENTITLEMENT_PROVISIONING_FAILED",
                    "Verified payment could not provision subscription entitlements; reconciliation is required");
        }
    }

    private void confirmCapturedRenewal(PaymentTransactionEntity tx, BillingWebhookEventEntity event) {
        if (tx.getTransactionType() == com.hyrrapp.modules.billing.entity.TransactionType.SUBSCRIPTION_RENEWAL
                && (subscriptionRenewalService == null
                || !subscriptionRenewalService.confirmCapturedRenewalPayment(tx.getId(), event.getEventId()))) {
            throw new NonRetryableWebhookException("RENEWAL_NOT_RECONCILED",
                    "Captured renewal transaction could not be matched to a pending renewal");
        }
    }

    private void handlePaymentFailed(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode paymentEntity = extractPaymentEntity(root);
        if (paymentEntity == null) {
            throw new NonRetryableWebhookException("MALFORMED_PAYLOAD", "Missing payment entity in payload");
        }

        String providerPaymentId = paymentEntity.path("id").asText(null);
        String providerOrderId = paymentEntity.path("order_id").asText(null);
        String errorCode = paymentEntity.path("error_code").asText("PAYMENT_FAILED");
        String errorDescription = paymentEntity.path("error_description").asText("Payment failed at provider");

        event.setProviderPaymentId(providerPaymentId);
        event.setProviderOrderId(providerOrderId);

        Optional<PaymentTransactionEntity> txOpt = Optional.empty();
        if (StringUtils.hasText(providerOrderId)) {
            txOpt = paymentTransactionRepository.findByProviderAndProviderOrderIdForUpdate(event.getProvider(), providerOrderId);
        }
        if (txOpt.isEmpty() && StringUtils.hasText(providerPaymentId)) {
            txOpt = paymentTransactionRepository.findByProviderAndProviderPaymentIdForUpdate(event.getProvider(), providerPaymentId);
        }

        if (txOpt.isPresent()) {
            PaymentTransactionEntity tx = txOpt.get();
            event.setPaymentTransactionId(tx.getId());
            event.setBillingAccountId(tx.getBillingAccountId());

            // Stale check: do not overwrite a successful transaction with late failure event
            if (tx.getStatus() != TransactionStatus.SUCCEEDED) {
                tx.setStatus(TransactionStatus.FAILED);
                tx.setFailureCode(errorCode);
                paymentTransactionRepository.save(tx);
                log.info("Transaction {} marked FAILED via webhook: {}", tx.getTransactionNo(), errorDescription);
            }
        }

        if (StringUtils.hasText(providerOrderId)) {
            checkoutSessionRepository.findByProviderOrderId(providerOrderId).ifPresent(session -> {
                if (session.getStatus() != CheckoutStatus.COMPLETED) {
                    session.setStatus(CheckoutStatus.FAILED);
                    session.setFailureCategory("PROVIDER_PAYMENT_FAILED");
                    session.setFailureReason(errorDescription);
                    checkoutSessionRepository.save(session);
                }
            });
        }
    }

    private void handleRefundProcessed(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode payload = root.path("payload");
        JsonNode refundEntity = payload.path("refund").path("entity");
        if (refundEntity.isMissingNode()) {
            refundEntity = payload.path("payment").path("entity");
        }
        if (refundEntity.isMissingNode() || refundEntity.isNull()) {
            throw new NonRetryableWebhookException("MALFORMED_REFUND_EVENT", "Refund webhook is missing its provider entity");
        }

        String providerRefundId = refundEntity.path("id").asText(null);
        String providerPaymentId = refundEntity.path("payment_id").asText(null);
        long amountPaise = refundEntity.path("amount").asLong(0);
        BigDecimal amount = (amountPaise > 0) ? BigDecimal.valueOf(amountPaise).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP) : null;
        String currency = refundEntity.path("currency").asText(null);
        if (!StringUtils.hasText(providerPaymentId) || !StringUtils.hasText(providerRefundId)) {
            throw new NonRetryableWebhookException("REFUND_IDENTIFIERS_MISSING", "Refund webhook is missing provider payment or refund ID");
        }
        if (!"refund.created".equalsIgnoreCase(event.getEventType()) && (amount == null || amount.signum() <= 0)) {
            throw new NonRetryableWebhookException("REFUND_AMOUNT_MISSING", "Refund completion webhook must include a positive amount");
        }

        event.setProviderPaymentId(providerPaymentId);

        Optional<PaymentTransactionEntity> providerTransaction = StringUtils.hasText(providerPaymentId)
                ? paymentTransactionRepository.findByProviderAndProviderPaymentIdForUpdate(event.getProvider(), providerPaymentId)
                : Optional.empty();
        if (providerTransaction.isEmpty()) {
            throw new NonRetryableWebhookException("REFUND_TRANSACTION_NOT_FOUND",
                    "Refund webhook payment does not match a transaction for the authenticated provider");
        }
        event.setPaymentTransactionId(providerTransaction.get().getId());
        event.setBillingAccountId(providerTransaction.get().getBillingAccountId());

        if (refundOrchestrationService == null) {
            throw new IllegalStateException("Refund orchestration service is unavailable for refund webhook processing");
        }
        boolean reconciled = refundOrchestrationService.processWebhookRefund(
                event.getProvider(), providerTransaction.get().getId(), providerPaymentId,
                providerRefundId, event.getEventType(), amount, currency, null);
        if (!reconciled) {
            event.setStatus(WebhookProcessingStatus.RECONCILIATION_REQUIRED);
            event.setFailureCategory("REFUND_RECONCILIATION_REQUIRED");
            event.setFailureReason("Provider refund could not be matched safely to a local refund and transaction");
        }
    }

    private void handleRefundFailed(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode payload = root.path("payload");
        JsonNode refundEntity = payload.path("refund").path("entity");
        if (refundEntity.isMissingNode()) {
            refundEntity = payload.path("payment").path("entity");
        }
        if (refundEntity.isMissingNode() || refundEntity.isNull()) {
            throw new NonRetryableWebhookException("MALFORMED_REFUND_EVENT", "Refund failure webhook is missing its provider entity");
        }

        String providerRefundId = refundEntity.path("id").asText(null);
        String providerPaymentId = refundEntity.path("payment_id").asText(null);
        String failureReason = refundEntity.path("error_description").asText("Refund failed at payment provider");

        if (!StringUtils.hasText(providerRefundId) || !StringUtils.hasText(providerPaymentId)) {
            throw new NonRetryableWebhookException("REFUND_IDENTIFIERS_MISSING", "Refund failure webhook is missing provider payment or refund ID");
        }

        event.setProviderPaymentId(providerPaymentId);

        Optional<PaymentTransactionEntity> providerTransaction = StringUtils.hasText(providerPaymentId)
                ? paymentTransactionRepository.findByProviderAndProviderPaymentIdForUpdate(event.getProvider(), providerPaymentId)
                : Optional.empty();
        if (providerTransaction.isEmpty()) {
            throw new NonRetryableWebhookException("REFUND_TRANSACTION_NOT_FOUND",
                    "Refund failure webhook payment does not match a transaction for the authenticated provider");
        }
        event.setPaymentTransactionId(providerTransaction.get().getId());
        event.setBillingAccountId(providerTransaction.get().getBillingAccountId());

        if (refundOrchestrationService == null) {
            throw new IllegalStateException("Refund orchestration service is unavailable for refund failure processing");
        }
        boolean reconciled = refundOrchestrationService.processWebhookRefund(
                event.getProvider(), providerTransaction.get().getId(), providerPaymentId,
                providerRefundId, "refund.failed", null, refundEntity.path("currency").asText(null), failureReason);
        if (!reconciled) {
            event.setStatus(WebhookProcessingStatus.RECONCILIATION_REQUIRED);
            event.setFailureCategory("REFUND_RECONCILIATION_REQUIRED");
            event.setFailureReason("Provider refund failure could not be matched safely to a local refund");
        }
    }

    private JsonNode extractPaymentEntity(JsonNode root) {
        JsonNode payload = root.path("payload");
        if (!payload.isMissingNode() && !payload.path("payment").isMissingNode()) {
            return payload.path("payment").path("entity");
        }
        if (!payload.isMissingNode() && !payload.path("order").isMissingNode()) {
            return payload.path("order").path("entity");
        }
        return null;
    }

    private JsonNode extractSubscriptionEntity(JsonNode root) {
        JsonNode payload = root.path("payload");
        if (!payload.isMissingNode() && !payload.path("subscription").isMissingNode()) {
            return payload.path("subscription").path("entity");
        }
        return null;
    }

    private void handleSubscriptionCharged(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode subEntity = extractSubscriptionEntity(root);
        String providerSubId = subEntity != null ? subEntity.path("id").asText(null) : null;
        JsonNode paymentEntity = extractPaymentEntity(root);
        String providerPaymentId = paymentEntity != null ? paymentEntity.path("id").asText(null) : null;
        SubscriptionEntity sub = requireProviderSubscription(providerSubId);
        requireReconciliationService();
        LocalDateTime periodEnd = null;
        if (subEntity != null && subEntity.has("current_end")) {
            long epochSec = subEntity.path("current_end").asLong(0);
            if (epochSec > 0) {
                periodEnd = LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond(epochSec), java.time.ZoneOffset.UTC);
            }
        }
        subscriptionReconciliationService.processSubscriptionRenewal(sub.getId(), providerPaymentId, periodEnd, event.getEventId());
    }

    private void handleSubscriptionUpdated(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode subEntity = extractSubscriptionEntity(root);
        String providerSubId = subEntity != null ? subEntity.path("id").asText(null) : null;
        SubscriptionEntity sub = requireProviderSubscription(providerSubId);
        requireReconciliationService();
        Long targetPlanId = sub.getPendingPlanId() != null ? sub.getPendingPlanId() : sub.getPlanId();
        Long targetPlanVersionId = sub.getPendingPlanVersionId() != null
                ? sub.getPendingPlanVersionId() : sub.getPlanVersionId();
        subscriptionReconciliationService.processSubscriptionUpgrade(
                sub.getId(), targetPlanId, targetPlanVersionId, true, "WEBHOOK", event.getEventId());
    }

    private void handleSubscriptionCancelled(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode subEntity = extractSubscriptionEntity(root);
        String providerSubId = subEntity != null ? subEntity.path("id").asText(null) : null;
        SubscriptionEntity sub = requireProviderSubscription(providerSubId);
        requireReconciliationService();
        subscriptionReconciliationService.processSubscriptionCancellation(sub.getId(), false, "Provider cancellation webhook", "WEBHOOK", event.getEventId());
    }

    private void handleSubscriptionExpired(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode subEntity = extractSubscriptionEntity(root);
        String providerSubId = subEntity != null ? subEntity.path("id").asText(null) : null;
        SubscriptionEntity sub = requireProviderSubscription(providerSubId);
        requireReconciliationService();
        subscriptionReconciliationService.processSubscriptionExpiry(sub.getId(), "Provider expired/halted webhook", "WEBHOOK", event.getEventId());
    }

    private void handleDisputeEvent(BillingWebhookEventEntity event, JsonNode root) {
        log.warn("Payment dispute webhook event received: {}. Flagging for reconciliation review.", event.getEventType());
        event.setStatus(WebhookProcessingStatus.RECONCILIATION_REQUIRED);
        event.setFailureCategory("DISPUTE_OPENED");
        event.setFailureReason("Provider dispute received; requires compliance investigation");
    }

    private void handleInvoicePaid(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode invoiceEntity = root.path("payload").path("invoice").path("entity");
        if (invoiceEntity.isMissingNode() || invoiceEntity.isNull()) {
            throw new NonRetryableWebhookException("MALFORMED_INVOICE_EVENT", "Invoice paid webhook is missing its invoice entity");
        }

        String providerInvoiceId = invoiceEntity.path("id").asText(null);
        String providerPaymentId = invoiceEntity.path("payment_id").asText(null);
        String providerOrderId = invoiceEntity.path("order_id").asText(null);
        String currency = invoiceEntity.path("currency").asText(null);
        long amountPaidMinor = invoiceEntity.path("amount_paid").asLong(0);
        if (amountPaidMinor <= 0 || !StringUtils.hasText(currency)
                || (!StringUtils.hasText(providerPaymentId) && !StringUtils.hasText(providerOrderId))) {
            throw new NonRetryableWebhookException("INCOMPLETE_INVOICE_EVENT",
                    "Invoice paid webhook is missing payment identity, amount, or currency");
        }

        event.setProviderPaymentId(providerPaymentId);
        event.setProviderOrderId(providerOrderId);

        Optional<PaymentTransactionEntity> txOpt = StringUtils.hasText(providerPaymentId)
                ? paymentTransactionRepository.findByProviderAndProviderPaymentIdForUpdate(event.getProvider(), providerPaymentId)
                : Optional.empty();
        if (txOpt.isEmpty() && StringUtils.hasText(providerOrderId)) {
            txOpt = paymentTransactionRepository.findByProviderAndProviderOrderIdForUpdate(event.getProvider(), providerOrderId);
        }
        if (txOpt.isEmpty()) {
            markReconciliationRequired(event, "INVOICE_PAYMENT_UNMATCHED",
                    "Provider invoice " + safeIdentifier(providerInvoiceId) + " has no matching payment transaction");
            return;
        }

        PaymentTransactionEntity tx = txOpt.get();
        event.setPaymentTransactionId(tx.getId());
        event.setBillingAccountId(tx.getBillingAccountId());
        if (tx.getProvider() != event.getProvider()
                || (StringUtils.hasText(providerPaymentId) && StringUtils.hasText(tx.getProviderPaymentId())
                && !providerPaymentId.equals(tx.getProviderPaymentId()))
                || (StringUtils.hasText(providerOrderId) && StringUtils.hasText(tx.getProviderOrderId())
                && !providerOrderId.equals(tx.getProviderOrderId()))) {
            throw new NonRetryableWebhookException("INVOICE_PAYMENT_ID_MISMATCH",
                    "Invoice paid webhook identifiers do not match the provider transaction");
        }

        if (tx.getStatus() != TransactionStatus.SUCCEEDED) {
            markReconciliationRequired(event, "INVOICE_PAYMENT_NOT_VERIFIED",
                    "Provider invoice reports payment before the transaction reached verified success");
            return;
        }

        if (invoiceRepository == null) {
            throw new IllegalStateException("Invoice repository is unavailable for invoice paid processing");
        }
        com.hyrrapp.modules.billing.entity.InvoiceEntity invoice = invoiceRepository.findByTransactionId(tx.getId())
                .orElse(null);
        if (invoice == null) {
            markReconciliationRequired(event, "INVOICE_NOT_FOUND",
                    "Verified payment has no linked local invoice");
            return;
        }

        if (!java.util.Objects.equals(invoice.getBillingAccountId(), tx.getBillingAccountId())) {
            throw new NonRetryableWebhookException("INVOICE_TENANT_MISMATCH",
                    "Invoice and payment transaction belong to different billing accounts");
        }
        if (!StringUtils.hasText(invoice.getCurrency()) || !invoice.getCurrency().equalsIgnoreCase(currency)) {
            throw new NonRetryableWebhookException("INVOICE_CURRENCY_MISMATCH",
                    "Invoice currency does not match the provider paid event");
        }

        BigDecimal paidAmount = BigDecimal.valueOf(amountPaidMinor, 2).setScale(2, RoundingMode.UNNECESSARY);
        if (!StringUtils.hasText(tx.getCurrency()) || !tx.getCurrency().equalsIgnoreCase(currency)) {
            throw new NonRetryableWebhookException("INVOICE_TRANSACTION_CURRENCY_MISMATCH",
                    "Verified payment transaction currency does not match the provider paid event");
        }
        if (tx.getAmount() == null || tx.getAmount().compareTo(paidAmount) != 0) {
            throw new NonRetryableWebhookException("INVOICE_TRANSACTION_AMOUNT_MISMATCH",
                    "Provider paid amount does not match the verified payment transaction amount");
        }
        BigDecimal due = invoice.getAmountDue() != null ? invoice.getAmountDue() : BigDecimal.ZERO;
        BigDecimal alreadyPaid = invoice.getAmountPaid() != null ? invoice.getAmountPaid() : BigDecimal.ZERO;
        if (invoice.getStatus() == com.hyrrapp.modules.billing.entity.InvoiceStatus.PAID && due.signum() == 0) {
            if (paidAmount.compareTo(alreadyPaid) == 0) {
                log.info("Invoice {} already settled; invoice.paid webhook is an idempotent confirmation", invoice.getInvoiceNumber());
                return;
            }
            markReconciliationRequired(event, "INVOICE_SETTLEMENT_CONFLICT",
                    "Provider paid amount conflicts with the already-settled local invoice");
            return;
        }
        if (due.signum() <= 0 || paidAmount.compareTo(due) != 0) {
            throw new NonRetryableWebhookException("INVOICE_AMOUNT_MISMATCH",
                    "Provider paid amount does not exactly match the invoice outstanding balance");
        }
        if (paymentAllocationService == null) {
            throw new IllegalStateException("Payment allocation service is unavailable for invoice settlement");
        }

        paymentAllocationService.allocatePayment(
                tx.getId(), invoice.getId(), paidAmount,
                "ALC-INVOICE-WH-" + event.getEventId(),
                "webhook-" + event.getProvider().name().toLowerCase());
        log.info("Invoice {} settled from verified provider invoice {} via transaction {}",
                invoice.getInvoiceNumber(), safeIdentifier(providerInvoiceId), tx.getTransactionNo());
    }

    private void markReconciliationRequired(BillingWebhookEventEntity event, String category, String reason) {
        event.setStatus(WebhookProcessingStatus.RECONCILIATION_REQUIRED);
        event.setFailureCategory(category);
        event.setFailureReason(reason);
    }

    private String safeIdentifier(String identifier) {
        return StringUtils.hasText(identifier) ? identifier : "unknown";
    }

    private SubscriptionEntity requireProviderSubscription(String providerSubId) {
        if (!StringUtils.hasText(providerSubId)) {
            throw new NonRetryableWebhookException("MISSING_PROVIDER_SUBSCRIPTION_ID",
                    "Subscription webhook is missing the provider subscription ID");
        }
        return subscriptionRepository.findByProviderSubscriptionId(providerSubId)
                .orElseThrow(() -> new NonRetryableWebhookException("SUBSCRIPTION_NOT_FOUND",
                        "Provider subscription ID does not match a local subscription"));
    }

    private void requireReconciliationService() {
        if (subscriptionReconciliationService == null) {
            throw new IllegalStateException("Subscription reconciliation service is unavailable");
        }
    }

    private void scheduleRetryOrDeadLetter(BillingWebhookEventEntity event, Exception ex) {
        if (event.getAttemptCount() >= event.getMaxAttempts()) {
            event.setStatus(WebhookProcessingStatus.DEAD_LETTERED);
            event.setFailureCategory("MAX_RETRIES_EXHAUSTED");
            event.setFailureReason(safeFailureReason(ex));
            log.error("Webhook event {} transitioned to DEAD_LETTERED after {} attempts", event.getEventId(), event.getAttemptCount());
            logAudit("webhook-system", "WEBHOOK_DEAD_LETTERED", "BillingWebhookEvent", event.getId().toString(),
                    "Webhook event exhausted max retry attempts: " + ex.getMessage(), null);
        } else {
            // Exponential backoff: 10s * 2^(attempts-1) up to 1 hour
            long delaySeconds = Math.min((long) (10 * Math.pow(2, Math.max(0, event.getAttemptCount() - 1))), 3600);
            event.setStatus(WebhookProcessingStatus.RETRY_SCHEDULED);
            event.setNextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
            event.setFailureCategory("TRANSIENT_PROCESSING_ERROR");
            event.setFailureReason(safeFailureReason(ex));
            log.warn("Webhook event {} scheduled for retry #{} in {} seconds", event.getEventId(), event.getAttemptCount() + 1, delaySeconds);
        }
    }

    private String safeFailureReason(Throwable throwable) {
        String safe = BillingSensitiveDataRedactor.sanitizeExceptionMessage(throwable);
        if (safe == null || safe.isBlank()) safe = "Webhook processing failed";
        return safe.length() <= 500 ? safe : safe.substring(0, 497) + "...";
    }

    @Override
    public BillingWebhookEventEntity retryEventManually(String eventId, String actor) {
        BillingWebhookEventEntity event = webhookEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found: " + eventId));

        log.info("Super admin {} manually triggering re-processing for webhook event {}", actor, eventId);
        event.setStatus(WebhookProcessingStatus.ACCEPTED);
        event.setNextRetryAt(LocalDateTime.now());
        webhookEventRepository.saveAndFlush(event);

        logAudit(actor, "WEBHOOK_MANUAL_RETRY_INITIATED", "BillingWebhookEvent", event.getId().toString(),
                "Manual re-processing initiated by " + actor, null);

        return processThroughProxy(eventId);
    }

    @Override
    public int processEligibleRetries() {
        LocalDateTime now = LocalDateTime.now();
        List<BillingWebhookEventEntity> retryEvents = webhookEventRepository.findDispatchableEvents(
                List.of(WebhookProcessingStatus.ACCEPTED, WebhookProcessingStatus.RETRY_SCHEDULED), now, PageRequest.of(0, 50));

        int processedCount = 0;
        for (BillingWebhookEventEntity evt : retryEvents) {
            try {
                processThroughProxy(evt.getEventId());
                processedCount++;
            } catch (Exception e) {
                log.error("Error executing scheduled retry for event {}: {}", evt.getEventId(), e.getMessage());
            }
        }

        // Reclaim stale processing events (stale lease > 5 minutes)
        List<BillingWebhookEventEntity> staleEvents = webhookEventRepository
                .findStaleProcessingEvents(WebhookProcessingStatus.PROCESSING, now.minusMinutes(5), PageRequest.of(0, 20));

        for (BillingWebhookEventEntity stale : staleEvents) {
            log.warn("Reclaiming stale webhook processing lease for event {}", stale.getEventId());
            try {
                processThroughProxy(stale.getEventId());
                processedCount++;
            } catch (Exception e) {
                log.error("Error reclaiming stale event {}: {}", stale.getEventId(), e.getMessage());
            }
        }

        return processedCount;
    }

    private BillingWebhookEventEntity processThroughProxy(String eventId) {
        return processingServiceProxy != null ? processingServiceProxy.processEvent(eventId) : processEvent(eventId);
    }

    private void logAudit(String actor, String action, String targetEntity, String targetId, String summary, String reason) {
        try {
            BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                    .actorEmail(actor != null ? actor : "system@hyrrapp.com")
                    .actorRole("SYSTEM")
                    .action(action)
                    .targetEntity(targetEntity)
                    .targetEntityId(targetId)
                    .safeSummary(summary)
                    .reason(reason)
                    .ipAddress("127.0.0.1")
                    .createdAt(LocalDateTime.now())
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception e) {
            log.error("Failed to write audit log: {}", e.getMessage());
        }
    }

    private static class NonRetryableWebhookException extends RuntimeException {
        private final String category;

        public NonRetryableWebhookException(String category, String message) {
            super(message);
            this.category = category;
        }

        public String getCategory() {
            return category;
        }
    }
}
