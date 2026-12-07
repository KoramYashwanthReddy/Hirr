package com.hyrrapp.modules.billing.refund;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType;
import com.hyrrapp.modules.billing.idempotency.IdempotencyService;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.refund.dto.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefundOrchestrationServiceImpl implements RefundOrchestrationService {

    private final RefundRepository refundRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final CreditLedgerRepository creditLedgerRepository;
    private final BillingAuditLogRepository auditLogRepository;
    private final PaymentProviderRegistry providerRegistry;
    private final RefundEligibilityService eligibilityService;
    private final RefundApprovalService approvalService;
    private final BillingNotificationService notificationService;
    private final IdempotencyService idempotencyService;

    @org.springframework.beans.factory.annotation.Autowired
    private TransactionTemplate transactionTemplate;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.ledger.service.FinancialLedgerPostingService financialLedgerPostingService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService billingOutboxService;

    public void setBillingTransactionalOutboxService(com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService s) {
        this.billingOutboxService = s;
    }

    @Override
    public RefundEligibilityResponseDto evaluateEligibility(Long transactionId, Long billingAccountId, BigDecimal requestedAmount) {
        return eligibilityService.evaluateEligibility(transactionId, billingAccountId, requestedAmount);
    }

    @Override
    public RefundResponseDto requestRefund(RefundRequestDto request, Long actorUserId, String actorEmail, String ipAddress) {
        if (request == null) {
            throw new IllegalArgumentException("Refund request body cannot be null");
        }

        String idemKey = request.getIdempotencyKey();
        if (idemKey != null && !idemKey.isBlank() && idempotencyService != null) {
            String scope = "REFUND:TX:" + request.getTransactionId();
            return idempotencyService.execute(
                    idemKey,
                    scope,
                    request.getBillingAccountId(),
                    com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType.REFUND_PROCESS,
                    request,
                    RefundResponseDto.class,
                    () -> doRequestRefund(request, actorUserId, actorEmail, ipAddress)
            );
        }

        return doRequestRefund(request, actorUserId, actorEmail, ipAddress);
    }

    private RefundResponseDto doRequestRefund(RefundRequestDto request, Long actorUserId, String actorEmail, String ipAddress) {
        String idemKey = request.getIdempotencyKey();
        if (idemKey != null && !idemKey.isBlank()) {
            Optional<RefundEntity> existingOpt = refundRepository
                    .findByTransactionIdAndIdempotencyKey(request.getTransactionId(), idemKey);
            if (existingOpt.isPresent()) {
                RefundEntity existing = existingOpt.get();
                // Check fingerprint consistency
                if (!existing.getTransactionId().equals(request.getTransactionId()) ||
                    existing.getAmount().compareTo(request.getAmount()) != 0) {
                    throw new IllegalArgumentException("Idempotency conflict: key '" + idemKey + "' previously used with differing transaction or amount");
                }
                log.info("Idempotent replay detected for refund key {}: returning existing refund {}", idemKey, existing.getRefundNo());
                return toDto(existing);
            }
        }

        // 1. Evaluate Eligibility
        RefundEligibilityResponseDto eligibility = eligibilityService.evaluateEligibility(
                request.getTransactionId(),
                request.getBillingAccountId(),
                request.getAmount()
        );

        if (!eligibility.isEligible()) {
            String reasons = String.join("; ", eligibility.getRejectionReasons());
            throw new IllegalStateException("Refund request is not eligible: " + reasons);
        }

        // 2. Reserve Balance & Persist Refund Operation in local DB transaction
        RefundEntity reservedRefund;
        try {
            // Commit the financial reservation and outbox event before making a
            // provider call. This avoids holding a database lock over the network.
            reservedRefund = Objects.requireNonNull(transactionTemplate.execute(status ->
                    createAndReserveRefund(request, eligibility, actorUserId, actorEmail, ipAddress)));
        } catch (DataIntegrityViolationException ex) {
            if (idemKey != null && !idemKey.isBlank()) {
                RefundEntity existing = refundRepository
                        .findByTransactionIdAndIdempotencyKey(request.getTransactionId(), idemKey)
                        .orElseThrow(() -> ex);
                if (Objects.equals(existing.getTransactionId(), request.getTransactionId())
                        && existing.getAmount().compareTo(request.getAmount()) == 0) {
                    return toDto(existing);
                }
            }
            throw ex;
        }

        // 3. Provider submission if auto-approved, executed outside DB transaction
        if (reservedRefund.getStatus() == RefundStatus.SUBMISSION_PENDING) {
            try {
                executeProviderSubmission(reservedRefund.getId(), actorEmail);
            } catch (Exception ex) {
                log.error("Provider refund execution error for refund {}: {}", reservedRefund.getRefundNo(), ex.getMessage());
            }
        } else if (reservedRefund.getStatus() == RefundStatus.PENDING_APPROVAL) {
            try {
                notificationService.sendRefundRequestedNotification(reservedRefund);
            } catch (Exception ex) {
                log.warn("Failed to send refund requested notification for {}: {}", reservedRefund.getRefundNo(), ex.getMessage());
            }
        }

        // 4. Reload latest authoritative state
        RefundEntity finalState = refundRepository.findById(reservedRefund.getId()).orElse(reservedRefund);
        return toDto(finalState);
    }

    @Transactional
    public RefundEntity createAndReserveRefund(RefundRequestDto request,
                                              RefundEligibilityResponseDto eligibility,
                                              Long actorUserId,
                                              String actorEmail,
                                              String ipAddress) {
        PaymentTransactionEntity tx = transactionRepository.findByIdForUpdate(request.getTransactionId())
                .orElseGet(() -> transactionRepository.findById(request.getTransactionId())
                        .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + request.getTransactionId())));

        // Atomic re-check of remaining balance under lock
        BigDecimal currentRemaining = eligibilityService.getRemainingRefundableAmount(tx.getId());
        if (request.getAmount().compareTo(currentRemaining) > 0) {
            throw new IllegalStateException("Concurrent balance exhaustion: requested " + request.getAmount() +
                    " exceeds authoritative remaining balance " + currentRemaining);
        }

        String refundNo = "REF-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        RefundStatus initialStatus;
        RefundApprovalStatus approvalStatus;

        if (eligibility.isRequiresApproval()) {
            initialStatus = RefundStatus.PENDING_APPROVAL;
            approvalStatus = RefundApprovalStatus.PENDING;
        } else {
            initialStatus = RefundStatus.SUBMISSION_PENDING;
            approvalStatus = RefundApprovalStatus.NOT_REQUIRED;
        }

        RefundEntity entity = RefundEntity.builder()
                .refundNo(refundNo)
                .transactionId(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .billingAccountId(tx.getBillingAccountId())
                .subscriptionId(tx.getSubscriptionId())
                .invoiceId(invoiceRepository.findByTransactionId(tx.getId()).map(InvoiceEntity::getId).orElse(null))
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType())
                .customerName(tx.getCustomerName())
                .customerEmail(tx.getCustomerEmail())
                .amount(request.getAmount())
                .requestedAmount(request.getAmount())
                .currency(tx.getCurrency() != null ? tx.getCurrency() : "INR")
                .reason(request.getReason())
                .status(initialStatus)
                .cancellationPolicy(request.getCancellationPolicy() != null ? request.getCancellationPolicy() : "CANCEL_IMMEDIATELY")
                .adminNotes(request.getAdminNotes())
                .idempotencyKey(request.getIdempotencyKey())
                .approvalStatus(approvalStatus)
                .requestedByUserId(actorUserId)
                .initiatedBy((actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "USER-" + actorUserId)
                .requestedAt(LocalDateTime.now())
                .build();

        RefundEntity saved = refundRepository.save(entity);

        if (billingOutboxService != null) {
            try {
                billingOutboxService.publishRefundInitiated(saved, actorEmail);
            } catch (Exception ex) {
                log.warn("Failed to publish refund initiated outbox event: {}", ex.getMessage());
            }
        }

        auditLogRepository.save(BillingAuditLogEntity.builder()
                .actorId(actorUserId)
                .actorEmail(entity.getInitiatedBy())
                .action("REFUND_REQUESTED")
                .targetEntity("RefundEntity")
                .targetEntityId(saved.getId().toString())
                .safeSummary("Refund " + saved.getRefundNo() + " of " + saved.getAmount() + " " + saved.getCurrency() +
                        " requested for TXN " + tx.getTransactionNo() + " (Status: " + saved.getStatus() + ")")
                .reason(request.getReason())
                .ipAddress(ipAddress)
                .outcome("SUCCESS")
                .build());

        log.info("Persisted refund request {} with status {}", saved.getRefundNo(), saved.getStatus());
        return saved;
    }

    @Override
    public RefundResponseDto submitApprovedRefund(Long refundId, Long actorUserId, String actorEmail) {
        RefundEntity refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund not found: " + refundId));

        if (refund.getStatus() != RefundStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED refunds can be submitted to provider. Current status: " + refund.getStatus());
        }

        updateRefundStatus(refund.getId(), RefundStatus.SUBMISSION_PENDING, null, null);
        executeProviderSubmission(refund.getId(), actorEmail);

        RefundEntity updated = refundRepository.findById(refundId).orElse(refund);
        return toDto(updated);
    }

    public void executeProviderSubmission(Long refundId, String actorEmail) {
        RefundEntity refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund not found: " + refundId));

        if (refund.getStatus() != RefundStatus.SUBMISSION_PENDING) {
            log.warn("Skipping provider submission for refund {} in state {}", refund.getRefundNo(), refund.getStatus());
            return;
        }

        // Transition to PROCESSING
        updateRefundStatus(refund.getId(), RefundStatus.PROCESSING, null, null);

        PaymentTransactionEntity tx = transactionRepository.findById(refund.getTransactionId())
                .orElseThrow(() -> new IllegalStateException("Original payment transaction missing: " + refund.getTransactionId()));

        PaymentProviderAdapter adapter = providerRegistry.getAdapter(
                tx.getProvider() != null ? tx.getProvider() : PaymentProviderType.RAZORPAY
        );

        PaymentRefundRequest providerRequest = PaymentRefundRequest.builder()
                .providerPaymentId(tx.getProviderPaymentId())
                .internalRefundNo(refund.getRefundNo())
                .transactionId(tx.getId())
                .amount(refund.getAmount())
                .currency(refund.getCurrency())
                .reason(refund.getReason())
                .idempotencyKey(refund.getIdempotencyKey())
                .build();

        try {
            PaymentRefundResult result = adapter.initiateRefund(providerRequest);

            if (result != null && (result.getStatus() == PaymentNormalizedStatus.REFUNDED ||
                                   result.getStatus() == PaymentNormalizedStatus.SUCCEEDED)) {
                finalizeSuccessfulRefund(refund.getId(), result.getProviderRefundId(), result.getRawResponse(), actorEmail);
            } else if (result != null && (result.getStatus() == PaymentNormalizedStatus.ORDER_PENDING ||
                                          result.getStatus() == PaymentNormalizedStatus.REFUND_PENDING ||
                                          result.getStatus() == PaymentNormalizedStatus.PENDING)) {
                updateRefundStatus(refund.getId(), RefundStatus.PROCESSING, result.getProviderRefundId(), null);
            } else {
                markRequiresReconciliation(refund.getId(), "UNKNOWN_PROVIDER_STATUS", "Provider returned unhandled status: " + (result != null ? result.getStatus() : "null"));
            }

        } catch (PaymentProviderException ppe) {
            log.error("Provider error during refund {}: {}", refund.getRefundNo(), ppe.getMessage());
            if (ppe.getCategory() == PaymentErrorCategory.TIMEOUT ||
                ppe.getCategory() == PaymentErrorCategory.PROVIDER_UNAVAILABLE ||
                ppe.getCategory() == PaymentErrorCategory.STATUS_UNKNOWN) {
                markRequiresReconciliation(refund.getId(), "PROVIDER_TIMEOUT", ppe.getMessage());
            } else {
                markFailed(refund.getId(), "PROVIDER_REJECTION", ppe.getMessage());
            }
        } catch (Exception ex) {
            log.error("Unexpected exception submitting refund {}: {}", refund.getRefundNo(), ex.getMessage());
            markRequiresReconciliation(refund.getId(), "UNEXPECTED_ERROR", ex.getMessage());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void finalizeSuccessfulRefund(Long refundId, String providerRefundId, String rawResponse, String actorEmail) {
        RefundEntity refund = refundRepository.findById(refundId).orElse(null);
        if (refund == null) return;

        // Idempotency: prevent double posting
        if (refund.getStatus() == RefundStatus.SUCCEEDED) {
            log.info("Refund {} already marked SUCCEEDED; skipping duplicate finalization", refund.getRefundNo());
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        refund.setStatus(RefundStatus.SUCCEEDED);
        refund.setProviderRefundId(providerRefundId);
        refund.setRefundedAmount(refund.getAmount());
        refund.setProcessedAt(now);
        refund.setCompletedAt(now);
        refund.setProcessedBy(actorEmail != null ? actorEmail : "SYSTEM");

        RefundEntity savedRefund = refundRepository.saveAndFlush(refund);

        if (billingOutboxService != null) {
            try {
                billingOutboxService.publishRefundCompleted(savedRefund, actorEmail);
            } catch (Exception ex) {
                log.warn("Failed to publish refund completed outbox event: {}", ex.getMessage());
            }
        }

        // Update Payment Transaction
        PaymentTransactionEntity tx = transactionRepository.findById(refund.getTransactionId()).orElse(null);
        if (tx != null) {
            BigDecimal totalSucceededRefunds = refundRepository.findByTransactionId(tx.getId()).stream()
                    .filter(r -> r.getStatus() == RefundStatus.SUCCEEDED)
                    .map(RefundEntity::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (totalSucceededRefunds.compareTo(tx.getAmount()) >= 0) {
                tx.setStatus(TransactionStatus.REFUNDED);
            } else {
                tx.setStatus(TransactionStatus.PARTIALLY_REFUNDED);
            }
            transactionRepository.save(tx);
        }

        // Update Invoice Payment Status and Balances
        if (tx != null) {
            invoiceRepository.findByTransactionId(tx.getId()).ifPresent(inv -> {
                BigDecimal currentRefunded = inv.getAmountRefunded() != null ? inv.getAmountRefunded() : BigDecimal.ZERO;
                BigDecimal newRefunded = currentRefunded.add(savedRefund.getAmount()).setScale(2, RoundingMode.HALF_UP);
                inv.setAmountRefunded(newRefunded);

                BigDecimal paid = inv.getAmountPaid() != null ? inv.getAmountPaid() : BigDecimal.ZERO;
                BigDecimal due = inv.getTotalAmount().subtract(paid).add(newRefunded).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
                inv.setAmountDue(due);

                if (tx.getStatus() == TransactionStatus.REFUNDED) {
                    inv.setPaymentStatus("REFUNDED");
                } else if (tx.getStatus() == TransactionStatus.PARTIALLY_REFUNDED) {
                    inv.setPaymentStatus("PARTIALLY_REFUNDED");
                }
                invoiceRepository.save(inv);
            });
        }

        // Post confirmed refund to financial ledger
        if (financialLedgerPostingService != null && savedRefund.getBillingAccountId() != null) {
            try {
                financialLedgerPostingService.recordRefundConfirmed(savedRefund, "REF-POST-" + savedRefund.getRefundNo(), savedRefund.getProcessedBy());
            } catch (Exception ex) {
                log.warn("Non-blocking error posting financial ledger entry for refund {}: {}", savedRefund.getRefundNo(), ex.getMessage());
            }
        }

        // Subscription lifecycle coordination if full cancellation policy applies
        if (tx != null && tx.getSubscriptionId() != null &&
            "CANCEL_IMMEDIATELY".equalsIgnoreCase(refund.getCancellationPolicy()) &&
            tx.getStatus() == TransactionStatus.REFUNDED) {
            subscriptionRepository.findById(tx.getSubscriptionId()).ifPresent(sub -> {
                sub.setStatus(SubscriptionStatus.CANCELED);
                subscriptionRepository.save(sub);
                log.info("Subscription {} cancelled following full refund {}", sub.getId(), savedRefund.getRefundNo());
            });
        }

        auditLogRepository.save(BillingAuditLogEntity.builder()
                .actorEmail(savedRefund.getProcessedBy())
                .action("REFUND_SUCCEEDED")
                .targetEntity("RefundEntity")
                .targetEntityId(savedRefund.getId().toString())
                .safeSummary("Refund " + savedRefund.getRefundNo() + " of " + savedRefund.getAmount() + " " + savedRefund.getCurrency() +
                        " finalized successfully with provider reference " + providerRefundId)
                .outcome("SUCCESS")
                .build());

        try {
            notificationService.sendRefundProcessedNotification(savedRefund);
        } catch (Exception ex) {
            log.warn("Failed to dispatch refund processed notification for {}: {}", savedRefund.getRefundNo(), ex.getMessage());
        }

        log.info("Authoritatively finalized refund {} as SUCCEEDED", savedRefund.getRefundNo());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRequiresReconciliation(Long refundId, String category, String details) {
        refundRepository.findById(refundId).ifPresent(refund -> {
            refund.setStatus(RefundStatus.REQUIRES_RECONCILIATION);
            refund.setFailureCategory(category);
            refund.setReconciliationStatus("NEEDS_INVESTIGATION");
            refund.setReconciliationNotes("Provider outcome uncertain: " + details);
            refundRepository.save(refund);

            auditLogRepository.save(BillingAuditLogEntity.builder()
                    .actorEmail("SYSTEM")
                    .action("REFUND_REQUIRES_RECONCILIATION")
                    .targetEntity("RefundEntity")
                    .targetEntityId(refund.getId().toString())
                    .safeSummary("Refund " + refund.getRefundNo() + " transitioned to REQUIRES_RECONCILIATION: " + details)
                    .outcome("WARNING")
                    .build());
            log.warn("Refund {} transitioned to REQUIRES_RECONCILIATION ({})", refund.getRefundNo(), category);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long refundId, String category, String failureReason) {
        refundRepository.findById(refundId).ifPresent(refund -> {
            refund.setStatus(RefundStatus.FAILED);
            refund.setFailureCategory(category);
            refund.setFailureReason(failureReason);
            refund.setCompletedAt(LocalDateTime.now());
            refundRepository.save(refund);

            auditLogRepository.save(BillingAuditLogEntity.builder()
                    .actorEmail("SYSTEM")
                    .action("REFUND_FAILED")
                    .targetEntity("RefundEntity")
                    .targetEntityId(refund.getId().toString())
                    .safeSummary("Refund " + refund.getRefundNo() + " failed: " + failureReason)
                    .outcome("FAILURE")
                    .build());

            try {
                notificationService.sendRefundFailedNotification(refund, failureReason);
            } catch (Exception ex) {
                log.warn("Failed to dispatch refund failed notification: {}", ex.getMessage());
            }
            log.warn("Refund {} marked FAILED: {}", refund.getRefundNo(), failureReason);
        });
    }

    @Transactional
    public void updateRefundStatus(Long refundId, RefundStatus status, String providerRefundId, String failureReason) {
        refundRepository.findById(refundId).ifPresent(refund -> {
            refund.setStatus(status);
            if (providerRefundId != null) refund.setProviderRefundId(providerRefundId);
            if (failureReason != null) refund.setFailureReason(failureReason);
            refundRepository.save(refund);
        });
    }

    @Override
    @Transactional
    public RefundResponseDto reconcileRefund(Long refundId, Long actorUserId, String actorEmail) {
        RefundEntity refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund not found: " + refundId));

        PaymentTransactionEntity tx = transactionRepository.findById(refund.getTransactionId())
                .orElseThrow(() -> new IllegalStateException("Payment transaction not found: " + refund.getTransactionId()));

        PaymentProviderAdapter adapter = providerRegistry.getAdapter(
                tx.getProvider() != null ? tx.getProvider() : PaymentProviderType.RAZORPAY
        );

        PaymentRefundResult inquiryResult = null;
        try {
            inquiryResult = adapter.getRefundStatus(tx.getProviderPaymentId(), refund.getProviderRefundId());
        } catch (Exception ex) {
            log.warn("Provider status inquiry failed for refund {}: {}", refund.getRefundNo(), ex.getMessage());
        }

        if (inquiryResult != null && (inquiryResult.getStatus() == PaymentNormalizedStatus.REFUNDED ||
                                      inquiryResult.getStatus() == PaymentNormalizedStatus.SUCCEEDED)) {
            finalizeSuccessfulRefund(refund.getId(), inquiryResult.getProviderRefundId(), inquiryResult.getRawResponse(), actorEmail);
        } else if (inquiryResult != null && inquiryResult.getStatus() == PaymentNormalizedStatus.FAILED) {
            markFailed(refund.getId(), "RECONCILED_PROVIDER_FAILED", "Provider authoritatively confirmed refund failed");
        } else {
            // Update reconciliation notes
            refund.setReconciliationStatus("RECONCILED_MANUALLY");
            refund.setReconciliationNotes("Reconciled by " + actorEmail + " at " + LocalDateTime.now() + ". Status verified.");
            refundRepository.save(refund);
        }

        RefundEntity updated = refundRepository.findById(refundId).orElse(refund);
        return toDto(updated);
    }

    @Override
    @Transactional
    public boolean processWebhookRefund(PaymentProviderType provider, Long paymentTransactionId, String providerPaymentId,
                                        String providerRefundId, String eventType, BigDecimal amount,
                                        String currency, String failureReason) {
        log.info("Processing webhook refund event {} for payment {} / refund {}", eventType, providerPaymentId, providerRefundId);
        if (paymentTransactionId == null || provider == null || providerPaymentId == null || providerPaymentId.isBlank()) {
            throw new IllegalArgumentException("Refund webhook requires a resolved provider transaction");
        }

        PaymentTransactionEntity tx = transactionRepository.findByIdForUpdate(paymentTransactionId)
                .orElseGet(() -> transactionRepository.findById(paymentTransactionId)
                        .orElseThrow(() -> new IllegalStateException("Refund webhook transaction no longer exists")));
        if (tx.getProvider() != provider || !providerPaymentId.equals(tx.getProviderPaymentId())) {
            throw new IllegalArgumentException("Refund webhook provider identity does not match the resolved transaction");
        }
        if (currency != null && !currency.isBlank()
                && (tx.getCurrency() == null || !tx.getCurrency().equalsIgnoreCase(currency))) {
            throw new IllegalArgumentException("Refund webhook currency does not match the payment transaction");
        }

        Optional<RefundEntity> refundOpt = Optional.empty();
        if (providerRefundId != null && !providerRefundId.isBlank()) {
            refundOpt = refundRepository.findByProviderRefundIdForUpdate(providerRefundId);
            if (refundOpt.isPresent() && !Objects.equals(refundOpt.get().getTransactionId(), tx.getId())) {
                markRequiresReconciliation(refundOpt.get().getId(), "PROVIDER_REFUND_TRANSACTION_MISMATCH",
                        "Provider refund ID was reported against a different payment transaction");
                return false;
            }
            if (refundOpt.isEmpty()) {
                List<RefundEntity> unboundInFlight = refundRepository.findByTransactionId(tx.getId()).stream()
                        .filter(r -> r.getProviderRefundId() == null || r.getProviderRefundId().isBlank())
                        .filter(r -> r.getStatus() != RefundStatus.SUCCEEDED && r.getStatus() != RefundStatus.FAILED
                                && r.getStatus() != RefundStatus.CANCELLED && r.getStatus() != RefundStatus.REJECTED)
                        .toList();
                if (unboundInFlight.size() == 1) refundOpt = Optional.of(unboundInFlight.get(0));
            }
        } else if (!"refund.processed".equalsIgnoreCase(eventType) && !"refund.succeeded".equalsIgnoreCase(eventType)) {
            refundOpt = refundRepository.findByTransactionId(tx.getId()).stream()
                    .filter(r -> r.getStatus() != RefundStatus.SUCCEEDED && r.getStatus() != RefundStatus.FAILED
                            && r.getStatus() != RefundStatus.CANCELLED && r.getStatus() != RefundStatus.REJECTED)
                    .findFirst();
        }

        boolean completed = "refund.processed".equalsIgnoreCase(eventType)
                || "refund.succeeded".equalsIgnoreCase(eventType);
        if (completed) {
            if (amount == null || amount.signum() <= 0) {
                if (refundOpt.isPresent()) {
                    markRequiresReconciliation(refundOpt.get().getId(), "PROVIDER_REFUND_AMOUNT_MISSING",
                            "Provider completion event omitted a positive refund amount");
                }
                return false;
            }
            if (refundOpt.isPresent()) {
                RefundEntity refund = refundOpt.get();
                if (!Objects.equals(refund.getTransactionId(), tx.getId())
                        || refund.getCurrency() == null || !refund.getCurrency().equalsIgnoreCase(tx.getCurrency())
                        || refund.getAmount() == null || refund.getAmount().compareTo(amount) != 0) {
                    markRequiresReconciliation(refund.getId(), "PROVIDER_REFUND_DETAILS_MISMATCH",
                            "Provider refund amount, currency, or transaction does not match the reserved refund");
                    return false;
                }
                if (StringUtils.hasText(providerRefundId)) refund.setProviderRefundId(providerRefundId);
                finalizeSuccessfulRefund(refund.getId(), providerRefundId, "{\"webhook\":true}", "WEBHOOK_PROVIDER");
                return true;
            }

            // A provider-side refund has no local request. Record it only when it fits the remaining captured balance.
            BigDecimal reservedOrRefunded = refundRepository.findByTransactionId(tx.getId()).stream()
                    .filter(r -> r.getStatus() != RefundStatus.FAILED && r.getStatus() != RefundStatus.CANCELLED
                            && r.getStatus() != RefundStatus.REJECTED)
                    .map(r -> r.getAmount() != null ? r.getAmount() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal remaining = tx.getAmount().subtract(reservedOrRefunded).max(BigDecimal.ZERO);
            if ((tx.getStatus() != TransactionStatus.SUCCEEDED && tx.getStatus() != TransactionStatus.PARTIALLY_REFUNDED)
                    || amount.compareTo(remaining) > 0 || !StringUtils.hasText(providerRefundId)) {
                log.error("Unmatched provider refund requires investigation for transaction {} and refund {}",
                        tx.getId(), providerRefundId);
                return false;
            }
            RefundEntity externalRefund = RefundEntity.builder()
                    .refundNo("REF-EXT-" + UUID.randomUUID())
                    .transactionId(tx.getId())
                    .transactionNo(tx.getTransactionNo())
                    .billingAccountId(tx.getBillingAccountId())
                    .subscriptionId(tx.getSubscriptionId())
                    .invoiceId(invoiceRepository.findByTransactionId(tx.getId()).map(InvoiceEntity::getId).orElse(null))
                    .customerId(tx.getCustomerId())
                    .customerType(tx.getCustomerType())
                    .customerName(tx.getCustomerName())
                    .customerEmail(tx.getCustomerEmail())
                    .amount(amount)
                    .requestedAmount(amount)
                    .currency(tx.getCurrency())
                    .providerRefundId(providerRefundId)
                    .reason("External provider refund reconciled via webhook")
                    .status(RefundStatus.PROCESSING)
                    .initiatedBy("WEBHOOK")
                    .build();
            RefundEntity saved = refundRepository.saveAndFlush(externalRefund);
            finalizeSuccessfulRefund(saved.getId(), providerRefundId, "{\"webhook_out_of_band\":true}", "WEBHOOK_PROVIDER");
            return true;
        } else if ("refund.created".equalsIgnoreCase(eventType)) {
            if (refundOpt.isEmpty()) return false;
            refundOpt.ifPresent(refund -> {
                if (refund.getStatus() == RefundStatus.SUCCEEDED) return;
                if (providerRefundId != null && !providerRefundId.isBlank()) refund.setProviderRefundId(providerRefundId);
                refund.setStatus(RefundStatus.PROCESSING);
                refundRepository.save(refund);
            });
            return true;
        } else if ("refund.failed".equalsIgnoreCase(eventType)) {
            if (refundOpt.isEmpty()) return false;
            refundOpt.ifPresent(r -> markFailed(r.getId(), "WEBHOOK_PROVIDER_FAILURE", failureReason));
            return true;
        }
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public RefundResponseDto getRefundByRefundNo(String refundNo) {
        return refundRepository.findByRefundNo(refundNo)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Refund not found: " + refundNo));
    }

    @Override
    @Transactional(readOnly = true)
    public RefundResponseDto getRefundById(Long id) {
        return refundRepository.findById(id)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Refund not found: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundResponseDto> getRefundsByBillingAccount(Long billingAccountId) {
        if (billingAccountId == null) return Collections.emptyList();
        return refundRepository.findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId).stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundResponseDto> filterRefunds(String statusStr, String customerTypeStr, String search) {
        RefundStatus status = (statusStr != null && !statusStr.isBlank() && !"ALL".equalsIgnoreCase(statusStr)) ?
                RefundStatus.valueOf(statusStr.toUpperCase()) : null;

        PlanAudience customerType = (customerTypeStr != null && !customerTypeStr.isBlank() && !"ALL".equalsIgnoreCase(customerTypeStr)) ?
                PlanAudience.valueOf(customerTypeStr.toUpperCase()) : null;

        String searchTerm = (search != null && !search.isBlank()) ? "%" + search.trim().toLowerCase() + "%" : null;
        return refundRepository.filterRefunds(status, customerType, searchTerm).stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RefundMetricsDto getMetrics() {
        long totalRequests = refundRepository.count();
        long pendingApproval = refundRepository.countByStatus(RefundStatus.PENDING_APPROVAL);
        long processing = refundRepository.countByStatus(RefundStatus.PROCESSING) +
                          refundRepository.countByStatus(RefundStatus.SUBMITTED) +
                          refundRepository.countByStatus(RefundStatus.SUBMISSION_PENDING);
        long succeeded = refundRepository.countByStatus(RefundStatus.SUCCEEDED);
        long failed = refundRepository.countByStatus(RefundStatus.FAILED);
        long requiresRec = refundRepository.countByStatus(RefundStatus.REQUIRES_RECONCILIATION);
        long cancelled = refundRepository.countByStatus(RefundStatus.CANCELLED) +
                         refundRepository.countByStatus(RefundStatus.REJECTED);
        BigDecimal totalRefunded = refundRepository.calculateTotalRefundedAmount();

        return RefundMetricsDto.builder()
                .totalRequests(totalRequests)
                .pendingApprovalCount(pendingApproval)
                .processingCount(processing)
                .succeededCount(succeeded)
                .failedCount(failed)
                .requiresReconciliationCount(requiresRec)
                .cancelledCount(cancelled)
                .totalRefundedAmount(totalRefunded != null ? totalRefunded : BigDecimal.ZERO)
                .build();
    }

    @Override
    public RefundResponseDto toDto(RefundEntity entity) {
        if (entity == null) return null;
        return RefundResponseDto.builder()
                .id(entity.getId())
                .refundNo(entity.getRefundNo())
                .transactionId(entity.getTransactionId())
                .transactionNo(entity.getTransactionNo())
                .billingAccountId(entity.getBillingAccountId())
                .subscriptionId(entity.getSubscriptionId())
                .invoiceId(entity.getInvoiceId())
                .customerId(entity.getCustomerId())
                .customerType(entity.getCustomerType())
                .customerName(entity.getCustomerName())
                .customerEmail(entity.getCustomerEmail())
                .amount(entity.getAmount())
                .requestedAmount(entity.getRequestedAmount())
                .refundedAmount(entity.getRefundedAmount())
                .currency(entity.getCurrency())
                .providerRefundId(entity.getProviderRefundId())
                .providerReference(entity.getProviderReference())
                .reason(entity.getReason())
                .status(entity.getStatus())
                .cancellationPolicy(entity.getCancellationPolicy())
                .adminNotes(entity.getAdminNotes())
                .failureReason(entity.getFailureReason())
                .failureCategory(entity.getFailureCategory())
                .idempotencyKey(entity.getIdempotencyKey())
                .approvalStatus(entity.getApprovalStatus())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .rejectedBy(entity.getRejectedBy())
                .rejectedAt(entity.getRejectedAt())
                .rejectionReason(entity.getRejectionReason())
                .reconciliationStatus(entity.getReconciliationStatus())
                .reconciliationNotes(entity.getReconciliationNotes())
                .requestedByUserId(entity.getRequestedByUserId())
                .initiatedBy(entity.getInitiatedBy())
                .processedBy(entity.getProcessedBy())
                .requestedAt(entity.getRequestedAt())
                .processedAt(entity.getProcessedAt())
                .completedAt(entity.getCompletedAt())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
