package com.hyrrapp.modules.billing.dunning;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.renewal.RecurringPaymentExecutionService;
import com.hyrrapp.modules.billing.renewal.RecurringPaymentRequest;
import com.hyrrapp.modules.billing.renewal.RecurringPaymentResult;
import com.hyrrapp.modules.billing.renewal.RenewalFailureCategory;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentRecoveryServiceImpl implements PaymentRecoveryService {

    private final PaymentRecoveryCaseRepository recoveryCaseRepository;
    private final PaymentRecoveryAttemptRepository recoveryAttemptRepository;
    private final PaymentFailureClassifier failureClassifier;
    private final DunningPolicyService dunningPolicyService;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingNotificationService notificationService;
    private final RecurringPaymentExecutionService recurringPaymentService;
    private final PaymentTransactionRepository transactionRepository;
    private final BillingScheduleCalculator scheduleCalculator;

    @Autowired(required = false)
    private BillingSecurityAuditService auditService;

    @Autowired(required = false)
    @Lazy
    private EntitlementProvisioningService entitlementProvisioningService;

    public void setEntitlementProvisioningService(EntitlementProvisioningService s) {
        this.entitlementProvisioningService = s;
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity createOrUpdateRecoveryCase(
            Long subscriptionId,
            RenewalFailureCategory renewalCategory,
            String rawReason,
            BigDecimal amount,
            String currency,
            String renewalOccurrenceRef,
            Long invoiceId,
            Long txId,
            String providerPaymentId) {

        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        PaymentFailureClassification classification = failureClassifier.classifyRenewalFailure(renewalCategory, rawReason);
        LocalDateTime now = LocalDateTime.now();

        // Check if an active recovery case already exists for this subscription
        Optional<PaymentRecoveryCaseEntity> existingCaseOpt = recoveryCaseRepository
                .findTopBySubscriptionIdAndStatusInOrderByCreatedAtDesc(
                        subscriptionId,
                        List.of(RecoveryStatus.OPEN, RecoveryStatus.RETRY_SCHEDULED, RecoveryStatus.PROCESSING,
                                RecoveryStatus.ACTION_REQUIRED, RecoveryStatus.OUTCOME_PENDING, RecoveryStatus.GRACE_PERIOD)
                );

        PaymentRecoveryCaseEntity recoveryCase;
        if (existingCaseOpt.isPresent()) {
            recoveryCase = existingCaseOpt.get();
            log.info("Updating existing payment recovery case: {}", recoveryCase.getRecoveryCaseRef());
            recoveryCase.setFailureCategory(classification.getCategory());
            recoveryCase.setCustomerSafeMessage(classification.getSanitizedCustomerMessage());
            recoveryCase.setInternalErrorDetails(classification.getDiagnosticReason());
            if (classification.isUnknownOutcome()) {
                recoveryCase.setStatus(RecoveryStatus.OUTCOME_PENDING);
            } else if (classification.isCustomerActionRequired()) {
                recoveryCase.setStatus(RecoveryStatus.ACTION_REQUIRED);
                recoveryCase.setCustomerActionRequired(true);
            }
        } else {
            String caseRef = "REC-SUB-" + sub.getId() + "-" + System.currentTimeMillis();
            LocalDateTime deadline = dunningPolicyService.calculateRecoveryDeadline(now);
            LocalDateTime nextRetry = classification.isRetryable() ? dunningPolicyService.calculateNextRetryTime(1, now) : null;
            LocalDateTime graceEnd = now.plusDays(dunningPolicyService.getGracePeriodDays());

            RecoveryStatus initialStatus = RecoveryStatus.OPEN;
            if (classification.isUnknownOutcome()) {
                initialStatus = RecoveryStatus.OUTCOME_PENDING;
            } else if (classification.isCustomerActionRequired()) {
                initialStatus = RecoveryStatus.ACTION_REQUIRED;
            } else if (classification.isRetryable()) {
                initialStatus = RecoveryStatus.RETRY_SCHEDULED;
            }

            recoveryCase = PaymentRecoveryCaseEntity.builder()
                    .recoveryCaseRef(caseRef)
                    .subscriptionId(sub.getId())
                    .billingAccountId(sub.getBillingAccountId() != null ? sub.getBillingAccountId() : 1L)
                    .customerId(sub.getCompanyId() != null ? sub.getCompanyId() : (sub.getUserId() != null ? sub.getUserId() : 1L))
                    .customerType(sub.getSubscriberType() != null ? sub.getSubscriberType() : PlanAudience.COMPANY)
                    .renewalOccurrenceRef(renewalOccurrenceRef)
                    .invoiceId(invoiceId)
                    .paymentTransactionId(txId)
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerPaymentId(providerPaymentId)
                    .failureCategory(classification.getCategory())
                    .status(initialStatus)
                    .attemptCount(0)
                    .maxAttempts(dunningPolicyService.getMaxAttempts())
                    .firstFailedAt(now)
                    .nextRetryAt(nextRetry)
                    .recoveryDeadline(deadline)
                    .gracePeriodEndDate(graceEnd)
                    .amount(amount != null ? amount : (sub.getCurrentPrice() != null ? sub.getCurrentPrice() : BigDecimal.ZERO))
                    .currency(currency != null ? currency : "INR")
                    .customerActionRequired(classification.isCustomerActionRequired())
                    .customerActionType(classification.getNextPermittedAction().name())
                    .customerSafeMessage(classification.getSanitizedCustomerMessage())
                    .internalErrorDetails(classification.getDiagnosticReason())
                    .build();

            log.info("Created new payment recovery case: {} for subscription ID: {}", caseRef, sub.getId());
        }

        // Apply Grace Period state on subscription
        sub.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);
        sub.setPaymentStatus("FAILED_RETRYING");
        if (sub.getGracePeriodEndDate() == null) {
            sub.setGracePeriodEndDate(recoveryCase.getGracePeriodEndDate());
        }
        subscriptionRepository.save(sub);

        PaymentRecoveryCaseEntity saved = recoveryCaseRepository.save(recoveryCase);

        // Send appropriate customer notification
        if (classification.isCustomerActionRequired()) {
            notificationService.sendDunningActionRequiredNotification(saved);
        } else {
            notificationService.sendDunningPaymentFailedNotification(saved);
        }

        return saved;
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity processRecoveryAttempt(Long recoveryCaseId, RecoveryAttemptType attemptType, String actor) {
        LocalDateTime now = LocalDateTime.now();

        PaymentRecoveryCaseEntity recoveryCase = recoveryCaseRepository.findByIdForUpdate(recoveryCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recovery case not found: " + recoveryCaseId));

        if (recoveryCase.isTerminal()) {
            log.warn("Cannot process attempt on terminal recovery case: {}", recoveryCase.getRecoveryCaseRef());
            return recoveryCase;
        }

        if (recoveryCase.getStatus() == RecoveryStatus.OUTCOME_PENDING) {
            throw new IllegalStateException("Recovery case is in OUTCOME_PENDING. Must be reconciled before charging.");
        }

        if (recoveryCase.isLocked(now)) {
            log.warn("Recovery case {} is currently locked by: {}", recoveryCase.getRecoveryCaseRef(), recoveryCase.getLockedBy());
            return recoveryCase;
        }

        // 1. Lease lock
        recoveryCase.setStatus(RecoveryStatus.PROCESSING);
        recoveryCase.setLockedBy(actor);
        recoveryCase.setLockedUntil(now.plusMinutes(5));
        recoveryCase = recoveryCaseRepository.save(recoveryCase);

        Long subscriptionId = recoveryCase.getSubscriptionId();
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        // If subscription is cancelled or already active/paid, cancel recovery case
        if (sub.getStatus() == SubscriptionStatus.CANCELED) {
            recoveryCase.setStatus(RecoveryStatus.CANCELLED);
            recoveryCase.setLockedUntil(null);
            log.info("Subscription cancelled. Marking recovery case {} CANCELLED.", recoveryCase.getRecoveryCaseRef());
            return recoveryCaseRepository.save(recoveryCase);
        }

        int nextAttemptNumber = recoveryCase.getAttemptCount() + 1;
        String idempotencyKey = "DUN-" + recoveryCase.getRecoveryCaseRef() + "-att-" + nextAttemptNumber;

        // Check if idempotency key was already executed
        Optional<PaymentRecoveryAttemptEntity> existingAttempt = recoveryAttemptRepository.findByIdempotencyKey(idempotencyKey);
        if (existingAttempt.isPresent()) {
            log.warn("Idempotency key {} already exists. Reusing prior attempt.", idempotencyKey);
            recoveryCase.setLockedUntil(null);
            return recoveryCaseRepository.save(recoveryCase);
        }

        long startTime = System.currentTimeMillis();

        // 2. Prepare and execute recurring payment
        RecurringPaymentRequest payReq = RecurringPaymentRequest.builder()
                .subscriptionId(sub.getId())
                .billingAccountId(sub.getBillingAccountId() != null ? sub.getBillingAccountId() : 1L)
                .renewalOccurrenceRef(recoveryCase.getRenewalOccurrenceRef() != null ? recoveryCase.getRenewalOccurrenceRef() : recoveryCase.getRecoveryCaseRef())
                .amount(recoveryCase.getAmount())
                .currency(recoveryCase.getCurrency())
                .provider(recoveryCase.getProvider())
                .mandateId(sub.getRecurringMandateId())
                .paymentMethodToken(sub.getStoredPaymentMethodId())
                .idempotencyKey(idempotencyKey)
                .periodStart(sub.getCurrentPeriodStart() != null ? sub.getCurrentPeriodStart() : now)
                .periodEnd(sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd() : now.plusMonths(1))
                .build();

        RecurringPaymentResult payResult = recurringPaymentService.executeRecurringCharge(payReq);
        long duration = System.currentTimeMillis() - startTime;

        // 3. Process outcome
        PaymentRecoveryAttemptEntity attempt = PaymentRecoveryAttemptEntity.builder()
                .recoveryCaseId(recoveryCase.getId())
                .attemptNumber(nextAttemptNumber)
                .attemptType(attemptType)
                .idempotencyKey(idempotencyKey)
                .provider(recoveryCase.getProvider())
                .providerPaymentId(payResult.getProviderPaymentId())
                .executedAt(now)
                .durationMs(duration)
                .actor(actor)
                .build();

        recoveryCase.setAttemptCount(nextAttemptNumber);
        recoveryCase.setLastAttemptAt(now);
        recoveryCase.setLockedUntil(null);

        if (payResult.isTimeoutOrUnknown()) {
            // UNKNOWN OUTCOME -> OUTCOME_PENDING (NO blind retry!)
            log.warn("Recovery attempt timed out for case {}. Setting OUTCOME_PENDING.", recoveryCase.getRecoveryCaseRef());
            attempt.setStatus("UNKNOWN");
            attempt.setFailureCategory(PaymentFailureCategory.UNKNOWN_PAYMENT_OUTCOME);
            attempt.setFailureReason("Provider timeout before authoritative confirmation");

            recoveryCase.setStatus(RecoveryStatus.OUTCOME_PENDING);
            recoveryCase.setFailureCategory(PaymentFailureCategory.UNKNOWN_PAYMENT_OUTCOME);
            recoveryCase.setReconciliationNotes("Provider timeout during attempt #" + nextAttemptNumber + ". Awaiting reconciliation.");
            recoveryCase.setCustomerSafeMessage("Payment confirmation is pending with your financial institution.");

        } else if (payResult.getStatus() == PaymentNormalizedStatus.SUCCEEDED ||
                   payResult.getStatus() == PaymentNormalizedStatus.AUTHORIZED) {
            // SUCCESSFUL RECOVERY
            log.info("Recovery attempt SUCCEEDED for case: {}. Finalizing period advancement.", recoveryCase.getRecoveryCaseRef());
            attempt.setStatus("SUCCESS");

            // Save transaction record
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-REC-" + System.currentTimeMillis())
                    .billingAccountId(recoveryCase.getBillingAccountId())
                    .subscriptionId(sub.getId())
                    .customerId(recoveryCase.getCustomerId())
                    .customerType(recoveryCase.getCustomerType())
                    .transactionType(TransactionType.SUBSCRIPTION_RENEWAL)
                    .planId(sub.getPlanId())
                    .amount(recoveryCase.getAmount())
                    .currency(recoveryCase.getCurrency())
                    .provider(recoveryCase.getProvider())
                    .providerOrderId(payResult.getProviderOrderId())
                    .providerPaymentId(payResult.getProviderPaymentId())
                    .status(TransactionStatus.SUCCEEDED)
                    .verificationOutcome("VERIFIED_SUCCESS")
                    .verificationMethod("HMAC_SHA256")
                    .createdAt(now)
                    .build();
            PaymentTransactionEntity savedTx = transactionRepository.save(tx);

            // Advance billing period on subscription
            LocalDateTime currentEnd = sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd() : now;
            LocalDateTime nextEnd = scheduleCalculator.calculateNextPeriodEnd(
                    currentEnd, sub.getEffectiveAnchorDay(), sub.getEffectiveIntervalUnit(), sub.getEffectiveIntervalCount()
            );

            sub.setCurrentPeriodStart(currentEnd);
            sub.setCurrentPeriodEnd(nextEnd);
            sub.setRenewalDate(now);
            sub.setNextBillingDate(nextEnd);
            sub.setStatus(SubscriptionStatus.ACTIVE);
            sub.setPaymentStatus("PAID");
            sub.setGracePeriodEndDate(null);
            sub.setRetryCount(0);
            subscriptionRepository.save(sub);

            // Provision entitlements via Module 16
            if (entitlementProvisioningService != null) {
                try {
                    entitlementProvisioningService.onSubscriptionRenewed(
                            sub, nextEnd, recoveryCase.getRenewalOccurrenceRef() != null ? recoveryCase.getRenewalOccurrenceRef() : recoveryCase.getRecoveryCaseRef()
                    );
                } catch (Exception ex) {
                    log.warn("Entitlement provisioning threw exception during recovery: {}", ex.getMessage());
                }
            }

            recoveryCase.setStatus(RecoveryStatus.RECOVERED);
            recoveryCase.setCompletedAt(now);
            recoveryCase.setPaymentTransactionId(savedTx.getId());
            recoveryCase.setCustomerSafeMessage("Payment successfully recovered. Subscription is active.");

            notificationService.sendDunningPaymentRecoveredNotification(recoveryCase);

        } else if (payResult.getStatus() == PaymentNormalizedStatus.REQUIRES_CUSTOMER_ACTION) {
            // CUSTOMER ACTION REQUIRED
            attempt.setStatus("ACTION_REQUIRED");
            attempt.setFailureCategory(PaymentFailureCategory.CUSTOMER_ACTION_REQUIRED);
            attempt.setFailureReason("Customer action required");

            recoveryCase.setStatus(RecoveryStatus.ACTION_REQUIRED);
            recoveryCase.setFailureCategory(PaymentFailureCategory.CUSTOMER_ACTION_REQUIRED);
            recoveryCase.setCustomerActionRequired(true);
            recoveryCase.setCustomerSafeMessage("Your bank requires additional authorization to complete this payment.");

            notificationService.sendDunningActionRequiredNotification(recoveryCase);

        } else {
            // CONFIRMED FAILURE / DECLINE
            PaymentFailureClassification classification = failureClassifier.classify(
                    null, payResult.getFailureReason(), payResult.getStatus(), null
            );

            attempt.setStatus("DECLINED");
            attempt.setFailureCategory(classification.getCategory());
            attempt.setFailureReason(payResult.getFailureReason());

            recoveryCase.setFailureCategory(classification.getCategory());
            recoveryCase.setCustomerSafeMessage(classification.getSanitizedCustomerMessage());
            recoveryCase.setInternalErrorDetails(payResult.getFailureReason());

            if (nextAttemptNumber < recoveryCase.getMaxAttempts() && now.isBefore(recoveryCase.getRecoveryDeadline())) {
                recoveryCase.setStatus(RecoveryStatus.RETRY_SCHEDULED);
                recoveryCase.setNextRetryAt(dunningPolicyService.calculateNextRetryTime(nextAttemptNumber + 1, now));
                notificationService.sendDunningPaymentFailedNotification(recoveryCase);
            } else {
                // EXHAUSTED ALL ATTEMPTS -> FINAL FAILURE
                log.warn("Recovery attempts exhausted for case: {}. Setting FINAL_FAILURE.", recoveryCase.getRecoveryCaseRef());
                recoveryCase.setStatus(RecoveryStatus.FINAL_FAILURE);
                sub.setStatus(SubscriptionStatus.PAST_DUE);
                sub.setPaymentStatus("UNPAID");
                subscriptionRepository.save(sub);
                notificationService.sendDunningFinalFailureNotification(recoveryCase);
            }
        }

        recoveryAttemptRepository.save(attempt);
        return recoveryCaseRepository.save(recoveryCase);
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity customerRetry(Long recoveryCaseId, Long customerId, String actor) {
        LocalDateTime now = LocalDateTime.now();

        PaymentRecoveryCaseEntity recoveryCase = recoveryCaseRepository.findByIdForUpdate(recoveryCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recovery case not found: " + recoveryCaseId));

        // Strict tenant isolation
        if (!recoveryCase.getCustomerId().equals(customerId)) {
            throw new SecurityException("Access denied: You do not own this payment recovery case.");
        }

        if (!dunningPolicyService.isCustomerRetryAllowed(recoveryCase, now)) {
            throw new IllegalStateException("Immediate retry is not allowed at this time. Please wait for the cooldown window or update your payment method.");
        }

        return processRecoveryAttempt(recoveryCaseId, RecoveryAttemptType.CUSTOMER_INITIATED, actor);
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity updatePaymentMethodAndRetry(
            Long recoveryCaseId, Long customerId, String paymentMethodToken, String mandateId, String actor) {

        PaymentRecoveryCaseEntity recoveryCase = recoveryCaseRepository.findByIdForUpdate(recoveryCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recovery case not found: " + recoveryCaseId));

        if (!recoveryCase.getCustomerId().equals(customerId)) {
            throw new SecurityException("Access denied: You do not own this payment recovery case.");
        }

        if (recoveryCase.isTerminal() || recoveryCase.getStatus() == RecoveryStatus.OUTCOME_PENDING) {
            throw new IllegalStateException("Payment method updates are not allowed while this recovery case is terminal or awaiting payment confirmation");
        }

        if ((paymentMethodToken == null || paymentMethodToken.isBlank())
                && (mandateId == null || mandateId.isBlank())) {
            throw new IllegalArgumentException("A tokenized payment method or mandate ID is required");
        }

        Long subscriptionId = recoveryCase.getSubscriptionId();
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        if (paymentMethodToken != null && !paymentMethodToken.isBlank()) {
            sub.setStoredPaymentMethodId(paymentMethodToken);
        }
        if (mandateId != null && !mandateId.isBlank()) {
            sub.setRecurringMandateId(mandateId);
        }
        sub.setRecurringConsentStatus("AUTHORIZED");
        subscriptionRepository.save(sub);

        recoveryCase.setCustomerActionRequired(false);
        recoveryCase.setStatus(RecoveryStatus.RETRY_SCHEDULED);
        recoveryCase.setFailureCategory(PaymentFailureCategory.CONFIRMED_PAYMENT_DECLINED);
        recoveryCase = recoveryCaseRepository.save(recoveryCase);

        return processRecoveryAttempt(recoveryCaseId, RecoveryAttemptType.CUSTOMER_INITIATED, actor);
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity adminRetry(Long recoveryCaseId, String actor) {
        return processRecoveryAttempt(recoveryCaseId, RecoveryAttemptType.ADMIN_MANUAL, actor);
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity adminReschedule(Long recoveryCaseId, LocalDateTime newRetryAt, String actor) {
        PaymentRecoveryCaseEntity recoveryCase = recoveryCaseRepository.findById(recoveryCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recovery case not found: " + recoveryCaseId));

        if (recoveryCase.isTerminal()) {
            throw new IllegalStateException("Cannot reschedule a terminal recovery case");
        }

        recoveryCase.setNextRetryAt(newRetryAt);
        recoveryCase.setStatus(RecoveryStatus.RETRY_SCHEDULED);
        recoveryCase.setReconciliationNotes("Rescheduled by " + actor + " to " + newRetryAt);
        return recoveryCaseRepository.save(recoveryCase);
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity reconcileCase(Long recoveryCaseId, String action, String providerPaymentId, String notes, String actor) {
        LocalDateTime now = LocalDateTime.now();

        PaymentRecoveryCaseEntity recoveryCase = recoveryCaseRepository.findById(recoveryCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recovery case not found: " + recoveryCaseId));

        if (notes == null || notes.isBlank()) {
            throw new IllegalArgumentException("Audit notes are required to reconcile a recovery case.");
        }

        recoveryCase.setReconciledBy(actor);
        recoveryCase.setReconciliationNotes(notes);

        if ("MARK_PAID".equalsIgnoreCase(action)) {
            SubscriptionEntity sub = subscriptionRepository.findById(recoveryCase.getSubscriptionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + recoveryCase.getSubscriptionId()));

            // Advance billing period
            LocalDateTime currentEnd = sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd() : now;
            LocalDateTime nextEnd = scheduleCalculator.calculateNextPeriodEnd(
                    currentEnd, sub.getEffectiveAnchorDay(), sub.getEffectiveIntervalUnit(), sub.getEffectiveIntervalCount()
            );

            sub.setCurrentPeriodStart(currentEnd);
            sub.setCurrentPeriodEnd(nextEnd);
            sub.setRenewalDate(now);
            sub.setNextBillingDate(nextEnd);
            sub.setStatus(SubscriptionStatus.ACTIVE);
            sub.setPaymentStatus("PAID");
            sub.setGracePeriodEndDate(null);
            subscriptionRepository.save(sub);

            if (entitlementProvisioningService != null) {
                try {
                    entitlementProvisioningService.onSubscriptionRenewed(
                            sub, nextEnd, recoveryCase.getRenewalOccurrenceRef() != null ? recoveryCase.getRenewalOccurrenceRef() : recoveryCase.getRecoveryCaseRef()
                    );
                } catch (Exception ignored) {}
            }

            recoveryCase.setStatus(RecoveryStatus.RECOVERED);
            recoveryCase.setCompletedAt(now);
            recoveryCase.setProviderPaymentId(providerPaymentId);
            recoveryCase.setCustomerSafeMessage("Payment verified and reconciled by administrator. Subscription active.");

        } else if ("MARK_DECLINED".equalsIgnoreCase(action)) {
            recoveryCase.setStatus(RecoveryStatus.FINAL_FAILURE);
            recoveryCase.setCustomerSafeMessage("Payment verified as declined. Subscription past due.");

        } else if ("RETRY_ALLOWED".equalsIgnoreCase(action)) {
            recoveryCase.setStatus(RecoveryStatus.RETRY_SCHEDULED);
            recoveryCase.setNextRetryAt(now.plusHours(1));
            recoveryCase.setCustomerSafeMessage("Payment reconciled. Retry scheduled.");
        } else {
            throw new IllegalArgumentException("Invalid reconciliation action: " + action);
        }

        return recoveryCaseRepository.save(recoveryCase);
    }

    @Override
    @Transactional
    public PaymentRecoveryCaseEntity closeCase(Long recoveryCaseId, String reason, String actor) {
        PaymentRecoveryCaseEntity recoveryCase = recoveryCaseRepository.findById(recoveryCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recovery case not found: " + recoveryCaseId));

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reason is required to close a recovery case.");
        }

        recoveryCase.setStatus(RecoveryStatus.CANCELLED);
        recoveryCase.setReconciledBy(actor);
        recoveryCase.setReconciliationNotes("Closed by " + actor + ": " + reason);
        recoveryCase.setLockedUntil(null);
        return recoveryCaseRepository.save(recoveryCase);
    }

    @Override
    @Transactional
    public int reclaimStalledLeases() {
        LocalDateTime now = LocalDateTime.now();
        List<PaymentRecoveryCaseEntity> stalled = recoveryCaseRepository.findAbandonedProcessingLeases(now, PageRequest.of(0, 50));
        int count = 0;
        for (PaymentRecoveryCaseEntity c : stalled) {
            log.warn("Reclaiming abandoned recovery case lease: {} locked by {}", c.getRecoveryCaseRef(), c.getLockedBy());
            c.setLockedBy(null);
            c.setLockedUntil(null);
            c.setStatus(RecoveryStatus.RETRY_SCHEDULED);
            recoveryCaseRepository.save(c);
            count++;
        }
        return count;
    }

    @Override
    public int runDunningBatch(int maxBatchSize) {
        LocalDateTime now = LocalDateTime.now();
        List<PaymentRecoveryCaseEntity> dueCases = recoveryCaseRepository.findDueCasesForExecution(
                RecoveryStatus.RETRY_SCHEDULED, now, PageRequest.of(0, maxBatchSize)
        );

        int processed = 0;
        for (PaymentRecoveryCaseEntity c : dueCases) {
            try {
                if (dunningPolicyService.isEligibleForAutomatedRetry(c, now)) {
                    processRecoveryAttempt(c.getId(), RecoveryAttemptType.AUTOMATED_SCHEDULED, "SYSTEM_DUNNING_SCHEDULER");
                    processed++;
                }
            } catch (Exception ex) {
                log.error("Error executing dunning retry for case {}: {}", c.getRecoveryCaseRef(), ex.getMessage());
            }
        }
        return processed;
    }

    @Override
    public DunningMetricsDto getMetrics() {
        long total = recoveryCaseRepository.count();
        long open = recoveryCaseRepository.countByStatus(RecoveryStatus.OPEN);
        long retries = recoveryCaseRepository.countByStatus(RecoveryStatus.RETRY_SCHEDULED);
        long actionReq = recoveryCaseRepository.countByStatus(RecoveryStatus.ACTION_REQUIRED);
        long outcomePending = recoveryCaseRepository.countByStatus(RecoveryStatus.OUTCOME_PENDING);
        long grace = recoveryCaseRepository.countByStatus(RecoveryStatus.GRACE_PERIOD);
        long recovered = recoveryCaseRepository.countByStatus(RecoveryStatus.RECOVERED);
        long finalFail = recoveryCaseRepository.countByStatus(RecoveryStatus.FINAL_FAILURE);
        long totalAtt = recoveryAttemptRepository.count();

        double successRate = total > 0 ? ((double) recovered / total) * 100.0 : 0.0;

        return DunningMetricsDto.builder()
                .totalCases(total)
                .openCases(open)
                .retriesScheduled(retries)
                .actionRequired(actionReq)
                .outcomePending(outcomePending)
                .inGracePeriod(grace)
                .recoveredCount(recovered)
                .finalFailureCount(finalFail)
                .totalAttempts(totalAtt)
                .recoverySuccessRate(Math.round(successRate * 100.0) / 100.0)
                .build();
    }

    @Override
    public Optional<PaymentRecoveryCaseEntity> getActiveCaseForSubscription(Long subscriptionId) {
        return recoveryCaseRepository.findTopBySubscriptionIdAndStatusInOrderByCreatedAtDesc(
                subscriptionId,
                List.of(RecoveryStatus.OPEN, RecoveryStatus.RETRY_SCHEDULED, RecoveryStatus.PROCESSING,
                        RecoveryStatus.ACTION_REQUIRED, RecoveryStatus.OUTCOME_PENDING, RecoveryStatus.GRACE_PERIOD)
        );
    }

    @Override
    public CustomerRecoverySummaryDto getCustomerSummary(Long subscriptionId, Long customerId) {
        Optional<PaymentRecoveryCaseEntity> activeCaseOpt = getActiveCaseForSubscription(subscriptionId);
        LocalDateTime now = LocalDateTime.now();

        if (activeCaseOpt.isEmpty()) {
            return CustomerRecoverySummaryDto.builder()
                    .hasActiveRecoveryCase(false)
                    .subscriptionId(subscriptionId)
                    .build();
        }

        PaymentRecoveryCaseEntity c = activeCaseOpt.get();
        if (customerId != null && !c.getCustomerId().equals(customerId)) {
            throw new SecurityException("Access denied: You do not own this subscription.");
        }

        int remaining = Math.max(0, c.getMaxAttempts() - c.getAttemptCount());
        boolean canRetry = dunningPolicyService.isCustomerRetryAllowed(c, now);

        return CustomerRecoverySummaryDto.builder()
                .hasActiveRecoveryCase(true)
                .recoveryCaseId(c.getId())
                .recoveryCaseRef(c.getRecoveryCaseRef())
                .subscriptionId(c.getSubscriptionId())
                .status(c.getStatus().name())
                .failureCategory(c.getFailureCategory() != null ? c.getFailureCategory().name() : null)
                .customerSafeMessage(c.getCustomerSafeMessage())
                .amount(c.getAmount())
                .currency(c.getCurrency())
                .nextRetryAt(c.getNextRetryAt())
                .attemptCount(c.getAttemptCount())
                .maxAttempts(c.getMaxAttempts())
                .attemptsRemaining(remaining)
                .gracePeriodEndDate(c.getGracePeriodEndDate())
                .canRetryNow(canRetry)
                .requiresPaymentMethodUpdate(c.getFailureCategory() != null && c.getFailureCategory().isCustomerActionRequired())
                .requiresAuthentication(c.getStatus() == RecoveryStatus.ACTION_REQUIRED)
                .lastAttemptAt(c.getLastAttemptAt())
                .build();
    }

    @Override
    public PaymentRecoveryCaseEntity getCaseById(Long recoveryCaseId) {
        return recoveryCaseRepository.findById(recoveryCaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Recovery case not found: " + recoveryCaseId));
    }

    @Override
    public PageResponse<PaymentRecoveryCaseDto> getCases(
            String search,
            RecoveryStatus status,
            PaymentFailureCategory category,
            int page,
            int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String searchTerm = (search != null && !search.isBlank()) ? "%" + search.trim().toLowerCase() + "%" : null;
        Page<PaymentRecoveryCaseEntity> paged = recoveryCaseRepository.filterRecoveryCases(
                status, category, searchTerm, pageable
        );

        return PageResponse.of(paged, PaymentRecoveryCaseDto::fromEntity);
    }
}
