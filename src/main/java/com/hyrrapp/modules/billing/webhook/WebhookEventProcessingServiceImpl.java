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

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationService subscriptionReconciliationService;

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
    @Transactional
    public BillingWebhookEventEntity processEvent(String eventId) {
        BillingWebhookEventEntity event = webhookEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found: " + eventId));

        // Skip if already in terminal processed state
        if (event.getStatus() == WebhookProcessingStatus.PROCESSED) {
            log.info("Webhook event {} already marked PROCESSED. Skipping execution.", eventId);
            return event;
        }

        // Atomically claim processing
        event.setStatus(WebhookProcessingStatus.PROCESSING);
        event.setLastAttemptAt(LocalDateTime.now());
        event.setAttemptCount(event.getAttemptCount() + 1);
        event = webhookEventRepository.saveAndFlush(event);

        try {
            JsonNode root = objectMapper.readTree(event.getRawPayload());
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

        } catch (NonRetryableWebhookException nrEx) {
            log.warn("Non-retryable error during webhook processing for event {}: {}", eventId, nrEx.getMessage());
            event.setStatus(WebhookProcessingStatus.FAILED);
            event.setFailureCategory(nrEx.getCategory());
            event.setFailureReason(nrEx.getMessage());
            return webhookEventRepository.saveAndFlush(event);

        } catch (Exception ex) {
            log.error("Transient error processing webhook event {}: {}", eventId, ex.getMessage());
            scheduleRetryOrDeadLetter(event, ex);
            return webhookEventRepository.saveAndFlush(event);
        }
    }

    private void handlePaymentCaptured(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode paymentEntity = extractPaymentEntity(root);
        if (paymentEntity == null) {
            throw new NonRetryableWebhookException("MALFORMED_PAYLOAD", "Missing payment entity in payload");
        }

        String providerPaymentId = paymentEntity.path("id").asText(null);
        String providerOrderId = paymentEntity.path("order_id").asText(null);
        long amountPaise = paymentEntity.path("amount").asLong(0);
        String currency = paymentEntity.path("currency").asText("INR");

        event.setProviderPaymentId(providerPaymentId);
        event.setProviderOrderId(providerOrderId);

        if (!StringUtils.hasText(providerOrderId) && !StringUtils.hasText(providerPaymentId)) {
            throw new NonRetryableWebhookException("MISSING_IDENTIFIERS", "Provider payment and order identifiers missing");
        }

        BigDecimal webhookAmount = BigDecimal.valueOf(amountPaise).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        // Find internal transaction
        Optional<PaymentTransactionEntity> txOpt = Optional.empty();
        if (StringUtils.hasText(providerOrderId)) {
            txOpt = paymentTransactionRepository.findByProviderOrderId(providerOrderId);
        }
        if (txOpt.isEmpty() && StringUtils.hasText(providerPaymentId)) {
            txOpt = paymentTransactionRepository.findByProviderPaymentId(providerPaymentId);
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

        event.setPaymentTransactionId(tx.getId());
        event.setBillingAccountId(tx.getBillingAccountId());

        // Stale event check: If transaction is already succeeded, do not duplicate
        if (tx.getStatus() == TransactionStatus.SUCCEEDED) {
            log.info("Transaction {} already SUCCEEDED. Idempotently completing webhook event without repeating activation.", tx.getTransactionNo());
            event.setStatus(WebhookProcessingStatus.PROCESSED);
            return;
        }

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

        // Update transaction to verified success
        tx.setStatus(TransactionStatus.SUCCEEDED);
        if (StringUtils.hasText(providerPaymentId)) {
            tx.setProviderPaymentId(providerPaymentId);
        }
        tx.setVerificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name());
        tx.setVerificationMethod("WEBHOOK_HMAC_SHA256");
        tx.setVerifiedAt(LocalDateTime.now());
        tx.setVerifiedBy("webhook-" + event.getProvider().name().toLowerCase());
        paymentTransactionRepository.save(tx);

        // Reconcile and fulfill subscription via CheckoutSession if present
        if (checkoutOpt.isPresent()) {
            CheckoutSessionEntity session = checkoutOpt.get();
            subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx);
            subscriptionActivationGuard.assertCheckoutSessionVerifiedBeforeActivation(session);

            if (session.getStatus() != CheckoutStatus.COMPLETED) {
                session.setStatus(CheckoutStatus.COMPLETED);
                session.setCompletedAt(LocalDateTime.now());
                session.setPaymentTransactionId(tx.getId());

                if (session.getSubscriptionId() != null) {
                    subscriptionRepository.findById(session.getSubscriptionId()).ifPresent(sub -> {
                        if (session.getBillingAccountId() != null && sub.getBillingAccountId() != null
                                && !session.getBillingAccountId().equals(sub.getBillingAccountId())) {
                            throw new NonRetryableWebhookException("CROSS_TENANT_MISMATCH",
                                    "Cross-tenant mismatch: Checkout session billing account " + session.getBillingAccountId()
                                            + " does not match subscription billing account " + sub.getBillingAccountId());
                        }
                        sub.setStatus(SubscriptionStatus.ACTIVE);
                        subscriptionRepository.save(sub);
                        if (entitlementProvisioningService != null) {
                            try {
                                entitlementProvisioningService.onSubscriptionActivated(sub, event.getEventId());
                            } catch (Exception ex) {
                                log.warn("Failed to provision entitlements for webhook event {}: {}", event.getEventId(), ex.getMessage());
                            }
                        }
                        log.info("Subscription {} activated via webhook reconciliation", sub.getId());
                    });
                }
                checkoutSessionRepository.save(session);
            }
        } else if (tx.getSubscriptionId() != null) {
            subscriptionRepository.findById(tx.getSubscriptionId()).ifPresent(sub -> {
                subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx);
                sub.setStatus(SubscriptionStatus.ACTIVE);
                subscriptionRepository.save(sub);
                if (entitlementProvisioningService != null) {
                    try {
                        entitlementProvisioningService.onSubscriptionActivated(sub, event.getEventId());
                    } catch (Exception ex) {
                        log.warn("Failed to provision entitlements for webhook event {}: {}", event.getEventId(), ex.getMessage());
                    }
                }
                log.info("Subscription {} activated via webhook reconciliation", sub.getId());
            });
        }

        // Generate authoritative invoice upon webhook confirmation if missing
        com.hyrrapp.modules.billing.entity.InvoiceEntity invoice = null;
        if (invoiceRepository != null && superAdminBillingService != null) {
            try {
                invoice = invoiceRepository.findByTransactionId(tx.getId())
                        .orElseGet(() -> superAdminBillingService.generateInvoice(tx));
            } catch (Exception ex) {
                log.warn("Invoice generation deferred or failed in webhook: {}", ex.getMessage());
            }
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
            }
        } else if (financialLedgerPostingService != null && tx.getBillingAccountId() != null) {
            try {
                financialLedgerPostingService.recordPaymentReceived(tx, "PAY-WH-" + event.getEventId(), "webhook-system");
                if (invoice != null) {
                    financialLedgerPostingService.recordInvoiceSettled(invoice, "INV-WH-" + event.getEventId(), "webhook-system");
                }
            } catch (Exception ex) {
                log.warn("Financial ledger posting failed in webhook {}: {}", event.getEventId(), ex.getMessage());
            }
        }

        logAudit("webhook-system", "WEBHOOK_PAYMENT_VERIFIED", "PaymentTransaction", tx.getId().toString(),
                "Payment " + providerPaymentId + " verified and transaction marked SUCCEEDED via webhook", null);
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
            txOpt = paymentTransactionRepository.findByProviderOrderId(providerOrderId);
        }
        if (txOpt.isEmpty() && StringUtils.hasText(providerPaymentId)) {
            txOpt = paymentTransactionRepository.findByProviderPaymentId(providerPaymentId);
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

        String providerRefundId = refundEntity.path("id").asText(null);
        String providerPaymentId = refundEntity.path("payment_id").asText(null);
        long amountPaise = refundEntity.path("amount").asLong(0);
        BigDecimal amount = (amountPaise > 0) ? BigDecimal.valueOf(amountPaise).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP) : null;

        event.setProviderPaymentId(providerPaymentId);

        if (refundOrchestrationService != null) {
            refundOrchestrationService.processWebhookRefund(providerPaymentId, providerRefundId, event.getEventType(), amount, null);
        } else if (StringUtils.hasText(providerPaymentId)) {
            paymentTransactionRepository.findByProviderPaymentId(providerPaymentId).ifPresent(tx -> {
                event.setPaymentTransactionId(tx.getId());
                event.setBillingAccountId(tx.getBillingAccountId());
                tx.setStatus(TransactionStatus.REFUNDED);
                paymentTransactionRepository.save(tx);
                log.info("Transaction {} marked REFUNDED via webhook fallback", tx.getTransactionNo());
            });
        }
    }

    private void handleRefundFailed(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode payload = root.path("payload");
        JsonNode refundEntity = payload.path("refund").path("entity");
        if (refundEntity.isMissingNode()) {
            refundEntity = payload.path("payment").path("entity");
        }

        String providerRefundId = refundEntity.path("id").asText(null);
        String providerPaymentId = refundEntity.path("payment_id").asText(null);
        String failureReason = refundEntity.path("error_description").asText("Refund failed at payment provider");

        event.setProviderPaymentId(providerPaymentId);

        if (refundOrchestrationService != null) {
            refundOrchestrationService.processWebhookRefund(providerPaymentId, providerRefundId, "refund.failed", null, failureReason);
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

        Long companyId = extractCompanyIdFromPayload(subEntity, root);
        Optional<SubscriptionEntity> subOpt = resolveSubscription(providerSubId, companyId);

        if (subOpt.isPresent() && subscriptionReconciliationService != null) {
            SubscriptionEntity sub = subOpt.get();
            LocalDateTime periodEnd = null;
            if (subEntity != null && subEntity.has("current_end")) {
                long epochSec = subEntity.path("current_end").asLong(0);
                if (epochSec > 0) {
                    periodEnd = LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond(epochSec), java.time.ZoneOffset.UTC);
                }
            }
            subscriptionReconciliationService.processSubscriptionRenewal(sub.getId(), providerPaymentId, periodEnd, event.getEventId());
        }
    }

    private void handleSubscriptionUpdated(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode subEntity = extractSubscriptionEntity(root);
        String providerSubId = subEntity != null ? subEntity.path("id").asText(null) : null;
        Long companyId = extractCompanyIdFromPayload(subEntity, root);
        Optional<SubscriptionEntity> subOpt = resolveSubscription(providerSubId, companyId);

        if (subOpt.isPresent() && subscriptionReconciliationService != null) {
            SubscriptionEntity sub = subOpt.get();
            Long targetPlanId = sub.getPendingPlanId() != null ? sub.getPendingPlanId() : sub.getPlanId();
            subscriptionReconciliationService.processSubscriptionUpgrade(sub.getId(), targetPlanId, 1, true, "WEBHOOK", event.getEventId());
        }
    }

    private void handleSubscriptionCancelled(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode subEntity = extractSubscriptionEntity(root);
        String providerSubId = subEntity != null ? subEntity.path("id").asText(null) : null;
        Long companyId = extractCompanyIdFromPayload(subEntity, root);
        Optional<SubscriptionEntity> subOpt = resolveSubscription(providerSubId, companyId);

        if (subOpt.isPresent() && subscriptionReconciliationService != null) {
            SubscriptionEntity sub = subOpt.get();
            subscriptionReconciliationService.processSubscriptionCancellation(sub.getId(), false, "Provider cancellation webhook", "WEBHOOK", event.getEventId());
        }
    }

    private void handleSubscriptionExpired(BillingWebhookEventEntity event, JsonNode root) {
        JsonNode subEntity = extractSubscriptionEntity(root);
        String providerSubId = subEntity != null ? subEntity.path("id").asText(null) : null;
        Long companyId = extractCompanyIdFromPayload(subEntity, root);
        Optional<SubscriptionEntity> subOpt = resolveSubscription(providerSubId, companyId);

        if (subOpt.isPresent() && subscriptionReconciliationService != null) {
            SubscriptionEntity sub = subOpt.get();
            subscriptionReconciliationService.processSubscriptionExpiry(sub.getId(), "Provider expired/halted webhook", "WEBHOOK", event.getEventId());
        }
    }

    private void handleDisputeEvent(BillingWebhookEventEntity event, JsonNode root) {
        log.warn("Payment dispute webhook event received: {}. Flagging for reconciliation review.", event.getEventType());
        event.setStatus(WebhookProcessingStatus.RECONCILIATION_REQUIRED);
        event.setFailureCategory("DISPUTE_OPENED");
        event.setFailureReason("Provider dispute received; requires compliance investigation");
    }

    private void handleInvoicePaid(BillingWebhookEventEntity event, JsonNode root) {
        log.info("Invoice paid webhook event received for eventId {}", event.getEventId());
    }

    private Long extractCompanyIdFromPayload(JsonNode subEntity, JsonNode root) {
        if (subEntity != null && subEntity.has("notes") && subEntity.path("notes").has("company_id")) {
            return subEntity.path("notes").path("company_id").asLong(0);
        }
        if (root.has("notes") && root.path("notes").has("company_id")) {
            return root.path("notes").path("company_id").asLong(0);
        }
        return null;
    }

    private Optional<SubscriptionEntity> resolveSubscription(String providerSubId, Long companyId) {
        if (StringUtils.hasText(providerSubId)) {
            Optional<SubscriptionEntity> opt = subscriptionRepository.findByProviderSubscriptionId(providerSubId);
            if (opt.isPresent()) return opt;
        }
        if (companyId != null && companyId > 0) {
            List<SubscriptionEntity> list = subscriptionRepository.findByCompanyId(companyId);
            if (!list.isEmpty()) return Optional.of(list.get(0));
        }
        return Optional.empty();
    }

    private void scheduleRetryOrDeadLetter(BillingWebhookEventEntity event, Exception ex) {
        if (event.getAttemptCount() >= event.getMaxAttempts()) {
            event.setStatus(WebhookProcessingStatus.DEAD_LETTERED);
            event.setFailureCategory("MAX_RETRIES_EXHAUSTED");
            event.setFailureReason("Retry attempts exhausted: " + ex.getMessage());
            log.error("Webhook event {} transitioned to DEAD_LETTERED after {} attempts", event.getEventId(), event.getAttemptCount());
            logAudit("webhook-system", "WEBHOOK_DEAD_LETTERED", "BillingWebhookEvent", event.getId().toString(),
                    "Webhook event exhausted max retry attempts: " + ex.getMessage(), null);
        } else {
            // Exponential backoff: 10s * 2^(attempts-1) up to 1 hour
            long delaySeconds = Math.min((long) (10 * Math.pow(2, Math.max(0, event.getAttemptCount() - 1))), 3600);
            event.setStatus(WebhookProcessingStatus.RETRY_SCHEDULED);
            event.setNextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
            event.setFailureCategory("TRANSIENT_PROCESSING_ERROR");
            event.setFailureReason(ex.getMessage());
            log.warn("Webhook event {} scheduled for retry #{} in {} seconds", event.getEventId(), event.getAttemptCount() + 1, delaySeconds);
        }
    }

    @Override
    @Transactional
    public BillingWebhookEventEntity retryEventManually(String eventId, String actor) {
        BillingWebhookEventEntity event = webhookEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found: " + eventId));

        log.info("Super admin {} manually triggering re-processing for webhook event {}", actor, eventId);
        event.setStatus(WebhookProcessingStatus.ACCEPTED);
        event.setNextRetryAt(LocalDateTime.now());
        webhookEventRepository.saveAndFlush(event);

        logAudit(actor, "WEBHOOK_MANUAL_RETRY_INITIATED", "BillingWebhookEvent", event.getId().toString(),
                "Manual re-processing initiated by " + actor, null);

        return processEvent(eventId);
    }

    @Override
    @Transactional
    public int processEligibleRetries() {
        LocalDateTime now = LocalDateTime.now();
        List<BillingWebhookEventEntity> retryEvents = webhookEventRepository
                .findByStatusAndNextRetryAtLessThanEqual(WebhookProcessingStatus.RETRY_SCHEDULED, now, PageRequest.of(0, 50));

        int processedCount = 0;
        for (BillingWebhookEventEntity evt : retryEvents) {
            try {
                processEvent(evt.getEventId());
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
                processEvent(stale.getEventId());
                processedCount++;
            } catch (Exception e) {
                log.error("Error reclaiming stale event {}: {}", stale.getEventId(), e.getMessage());
            }
        }

        return processedCount;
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
