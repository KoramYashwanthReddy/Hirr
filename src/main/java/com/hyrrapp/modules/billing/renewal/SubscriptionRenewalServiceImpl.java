package com.hyrrapp.modules.billing.renewal;

import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType;
import com.hyrrapp.modules.billing.idempotency.IdempotencyService;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionRenewalServiceImpl implements SubscriptionRenewalService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionRenewalRepository renewalRepository;
    private final RenewalEligibilityService eligibilityService;
    private final RenewalPricingService pricingService;
    private final RecurringPaymentExecutionService recurringPaymentService;
    private final BillingScheduleCalculator scheduleCalculator;
    private final PaymentTransactionRepository transactionRepository;
    private final BillingSettingRepository settingRepository;

    @Autowired(required = false)
    private BillingNotificationService notificationService;

    @Autowired(required = false)
    private SubscriptionLifecycleService lifecycleService;

    @Autowired(required = false)
    private EntitlementProvisioningService entitlementProvisioningService;

    @Autowired(required = false)
    @Lazy
    private SuperAdminBillingService superAdminBillingService;

    @Autowired(required = false)
    private IdempotencyService idempotencyService;

    @Autowired(required = false)
    @Lazy
    private com.hyrrapp.modules.billing.dunning.PaymentRecoveryService paymentRecoveryService;

    // Setter methods for test injection
    public void setNotificationService(BillingNotificationService s) { this.notificationService = s; }
    public void setLifecycleService(SubscriptionLifecycleService s) { this.lifecycleService = s; }
    public void setEntitlementProvisioningService(EntitlementProvisioningService s) { this.entitlementProvisioningService = s; }
    public void setSuperAdminBillingService(SuperAdminBillingService s) { this.superAdminBillingService = s; }
    public void setIdempotencyService(IdempotencyService s) { this.idempotencyService = s; }
    public void setPaymentRecoveryService(com.hyrrapp.modules.billing.dunning.PaymentRecoveryService s) { this.paymentRecoveryService = s; }

    @Override
    @Transactional
    public RenewalExecutionSummaryDto processAllDueRenewals(String workerId) {
        String worker = (workerId != null && !workerId.isBlank()) ? workerId : "WORKER-DEFAULT";
        LocalDateTime now = LocalDateTime.now();
        log.info("Starting automated renewal cycle by worker: {} at {}", worker, now);

        int reclaimed = reclaimAbandonedLeases();

        List<SubscriptionStatus> eligibleStatuses = List.of(
                SubscriptionStatus.ACTIVE,
                SubscriptionStatus.TRIALING,
                SubscriptionStatus.IN_GRACE_PERIOD,
                SubscriptionStatus.CANCEL_SCHEDULED
        );

        List<SubscriptionEntity> dueSubs = subscriptionRepository.findByNextBillingDateBeforeAndStatusIn(now, eligibleStatuses);
        int totalScanned = dueSubs.size();
        int renewed = 0;
        int failed = 0;
        int paymentRequired = 0;
        int expiredOrCancelled = 0;
        List<String> details = new ArrayList<>();

        for (SubscriptionEntity sub : dueSubs) {
            try {
                RenewalEligibilityResult eval = eligibilityService.evaluateEligibility(sub, now);
                if (eval.getAction() == RenewalEligibilityResult.EligibilityAction.EXPIRE_CANCELLED ||
                    eval.getAction() == RenewalEligibilityResult.EligibilityAction.EXPIRE_NON_RENEWING) {
                    expireNonRenewingSubscription(sub, eval.getReason(), worker);
                    expiredOrCancelled++;
                    details.add("Subscription " + sub.getId() + " expired: " + eval.getReason());
                    continue;
                }

                if (!eval.isEligible()) {
                    continue;
                }

                SubscriptionRenewalEntity record = processSingleRenewal(sub, worker);
                if (record != null) {
                    if (record.getStatus() == RenewalStatus.COMPLETED) {
                        renewed++;
                        details.add("Subscription " + sub.getId() + " renewed successfully (Ref: " + record.getRenewalOccurrenceRef() + ")");
                    } else if (record.getStatus() == RenewalStatus.PAYMENT_REQUIRED) {
                        paymentRequired++;
                        details.add("Subscription " + sub.getId() + " requires customer payment");
                    } else {
                        failed++;
                        details.add("Subscription " + sub.getId() + " renewal " + record.getStatus() + ": " + record.getFailureReason());
                    }
                }
            } catch (Exception e) {
                log.error("Unhandled error processing renewal for subId: {}", sub.getId(), e);
                failed++;
                details.add("Subscription " + sub.getId() + " failed with error: " + e.getMessage());
            }
        }

        log.info("Automated renewal cycle completed: {} scanned, {} renewed, {} failed, {} payment-required, {} expired",
                totalScanned, renewed, failed, paymentRequired, expiredOrCancelled);

        return RenewalExecutionSummaryDto.builder()
                .totalScanned(totalScanned)
                .renewedCount(renewed)
                .failedCount(failed)
                .paymentRequiredCount(paymentRequired)
                .expiredOrCancelledCount(expiredOrCancelled)
                .reclaimedLeasesCount(reclaimed)
                .executedAt(now)
                .details(details)
                .build();
    }

    @Override
    @Transactional
    public SubscriptionRenewalEntity processSingleRenewal(Long subscriptionId, String actorEmail) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));
        return processSingleRenewal(sub, actorEmail);
    }

    @Override
    @Transactional
    public SubscriptionRenewalEntity processSingleRenewal(SubscriptionEntity sub, String actorEmail) {
        LocalDateTime now = LocalDateTime.now();

        // 1. Evaluate eligibility
        RenewalEligibilityResult eval = eligibilityService.evaluateEligibility(sub, now);
        if (eval.getAction() == RenewalEligibilityResult.EligibilityAction.EXPIRE_CANCELLED ||
            eval.getAction() == RenewalEligibilityResult.EligibilityAction.EXPIRE_NON_RENEWING) {
            expireNonRenewingSubscription(sub, eval.getReason(), actorEmail);
            return null;
        }

        if (!eval.isEligible()) {
            List<SubscriptionRenewalEntity> recentRenewals = renewalRepository.findBySubscriptionIdOrderByScheduledRenewalTimeDesc(sub.getId());
            for (SubscriptionRenewalEntity r : recentRenewals) {
                if (r.getStatus() == RenewalStatus.COMPLETED &&
                    (sub.getCurrentPeriodEnd() == null || r.getPeriodEnd().isEqual(sub.getCurrentPeriodEnd()))) {
                    log.info("Subscription {} already has COMPLETED renewal for current period {}. Returning idempotently.",
                            sub.getId(), r.getRenewalOccurrenceRef());
                    return r;
                }
            }
            log.warn("Subscription {} is not eligible for renewal: {}", sub.getId(), eval.getReason());
            return null;
        }

        // 2. Calculate period boundaries
        LocalDateTime periodStart = sub.getEffectiveCurrentPeriodEnd() != null ? sub.getEffectiveCurrentPeriodEnd() : now;
        LocalDateTime periodEnd = scheduleCalculator.calculateNextPeriodEnd(
                periodStart, sub.getEffectiveAnchorDay(), sub.getEffectiveIntervalUnit(), sub.getEffectiveIntervalCount()
        );

        String occurrenceRef = "REN-" + sub.getId() + "-" + periodStart.toLocalDate() + "-" + periodEnd.toLocalDate();

        // 3. Check existing occurrence
        Optional<SubscriptionRenewalEntity> existingOpt = renewalRepository.findByRenewalOccurrenceRef(occurrenceRef);
        if (existingOpt.isPresent()) {
            SubscriptionRenewalEntity existing = existingOpt.get();
            if (existing.getStatus() == RenewalStatus.COMPLETED) {
                log.info("Renewal occurrence {} already COMPLETED. Returning idempotently.", occurrenceRef);
                return existing;
            }
            if (existing.getStatus() == RenewalStatus.PROCESSING && existing.isLocked(now)) {
                log.warn("Renewal occurrence {} is currently locked by worker: {}", occurrenceRef, existing.getLockedBy());
                return existing;
            }
            if (existing.getStatus() == RenewalStatus.FAILED_FINAL || existing.getStatus() == RenewalStatus.CANCELLED) {
                log.warn("Renewal occurrence {} is in terminal non-payable status: {}", occurrenceRef, existing.getStatus());
                return existing;
            }
        }

        // 4. Resolve authoritative pricing
        RenewalPricingSnapshot priceSnapshot = pricingService.calculateRenewalPrice(
                sub, eval.getEffectivePlanId(), eval.getEffectivePlanVersionId()
        );

        // 5. Initialize or claim renewal occurrence
        SubscriptionRenewalEntity renewal = existingOpt.orElseGet(() -> SubscriptionRenewalEntity.builder()
                .subscriptionId(sub.getId())
                .billingAccountId(sub.getBillingAccountId() != null ? sub.getBillingAccountId() : 1L)
                .renewalOccurrenceRef(occurrenceRef)
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .scheduledRenewalTime(sub.getNextBillingDate() != null ? sub.getNextBillingDate() : now)
                .status(RenewalStatus.SCHEDULED)
                .planId(priceSnapshot.getPlanId())
                .planVersionId(priceSnapshot.getPlanVersionId())
                .planCode(priceSnapshot.getPlanCode())
                .billingInterval(priceSnapshot.getBillingInterval())
                .amount(priceSnapshot.getFinalAmount())
                .currency(priceSnapshot.getCurrency())
                .pricingSnapshotJson(priceSnapshot.getSnapshotJson())
                .build());

        renewal.setStatus(RenewalStatus.PROCESSING);
        renewal.setLockedBy(actorEmail);
        renewal.setLockedUntil(now.plusMinutes(5));
        renewal.setLastAttemptAt(now);
        renewal.setAttemptCount(renewal.getAttemptCount() + 1);

        renewal = renewalRepository.save(renewal);

        // 6. Check recurring payment consent
        if (sub.getRecurringConsentStatus() != null && "REVOKED".equalsIgnoreCase(sub.getRecurringConsentStatus())) {
            log.warn("Customer recurring consent revoked for sub: {}", sub.getId());
            renewal.setStatus(RenewalStatus.PAYMENT_REQUIRED);
            renewal.setFailureCategory(RenewalFailureCategory.CONSENT_REVOKED);
            renewal.setFailureReason("Customer recurring payment consent has been revoked");
            renewal.setLockedUntil(null);
            renewalRepository.save(renewal);
            handleFailedPaymentGracePeriod(sub, "Recurring payment consent revoked");
            if (paymentRecoveryService != null) {
                try {
                    paymentRecoveryService.createOrUpdateRecoveryCase(
                            sub.getId(), renewal.getFailureCategory(), renewal.getFailureReason(),
                            renewal.getAmount(), renewal.getCurrency(), occurrenceRef, null, null, null
                    );
                } catch (Exception ex) {
                    log.warn("Failed to create recovery case for revoked consent: {}", ex.getMessage());
                }
            }
            return renewal;
        }

        // 7. Execute Recurring Payment through Adapter
        String customerId = sub.getCompanyId() != null ? "cust_comp_" + sub.getCompanyId() : "cust_usr_" + sub.getUserId();
        RecurringPaymentRequest payReq = RecurringPaymentRequest.builder()
                .subscriptionId(sub.getId())
                .billingAccountId(sub.getBillingAccountId())
                .customerId(customerId)
                .renewalOccurrenceRef(occurrenceRef)
                .amount(renewal.getAmount())
                .currency(renewal.getCurrency())
                .provider(PaymentProviderType.RAZORPAY)
                .mandateId(sub.getRecurringMandateId())
                .paymentMethodToken(sub.getStoredPaymentMethodId())
                .idempotencyKey(occurrenceRef + "-att-" + renewal.getAttemptCount())
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .build();

        RecurringPaymentResult payResult = recurringPaymentService.executeRecurringCharge(payReq);

        // 8. Handle Payment Outcomes
        if (payResult.isTimeoutOrUnknown()) {
            log.warn("Payment outcome unknown / timed out for renewal: {}", occurrenceRef);
            renewal.setStatus(RenewalStatus.OUTCOME_UNKNOWN);
            renewal.setReconciliationStatus("RECONCILIATION_REQUIRED");
            renewal.setFailureCategory(RenewalFailureCategory.PROVIDER_TIMEOUT);
            renewal.setFailureReason("Provider timeout before authoritative confirmation");
            renewal.setLockedUntil(null);
            renewal = renewalRepository.save(renewal);
            handleFailedPaymentGracePeriod(sub, "Payment provider timeout");
            if (paymentRecoveryService != null) {
                try {
                    paymentRecoveryService.createOrUpdateRecoveryCase(
                            sub.getId(), renewal.getFailureCategory(), renewal.getFailureReason(),
                            renewal.getAmount(), renewal.getCurrency(), occurrenceRef, null, null, payResult.getProviderPaymentId()
                    );
                } catch (Exception ex) {
                    log.warn("Failed to create recovery case for timeout: {}", ex.getMessage());
                }
            }
            return renewal;
        }

        if (payResult.isRequiresCustomerAction() || payResult.getFailureCategory() == RenewalFailureCategory.MANDATE_INVALID) {
            log.warn("Customer action required for renewal: {} (category: {})", occurrenceRef, payResult.getFailureCategory());
            renewal.setStatus(RenewalStatus.PAYMENT_REQUIRED);
            renewal.setFailureCategory(payResult.getFailureCategory() != null ? payResult.getFailureCategory() : RenewalFailureCategory.MANDATE_INVALID);
            renewal.setFailureReason(payResult.getFailureReason() != null ? payResult.getFailureReason() : "Customer payment action required");
            renewal.setLockedUntil(null);
            renewal = renewalRepository.save(renewal);
            handleFailedPaymentGracePeriod(sub, renewal.getFailureReason());
            if (paymentRecoveryService != null) {
                try {
                    paymentRecoveryService.createOrUpdateRecoveryCase(
                            sub.getId(), renewal.getFailureCategory(), renewal.getFailureReason(),
                            renewal.getAmount(), renewal.getCurrency(), occurrenceRef, null, null, payResult.getProviderPaymentId()
                    );
                } catch (Exception ex) {
                    log.warn("Failed to create recovery case for customer action required: {}", ex.getMessage());
                }
            }
            return renewal;
        }

        if (payResult.getStatus() != PaymentNormalizedStatus.AUTHORIZED &&
            payResult.getStatus() != PaymentNormalizedStatus.SUCCEEDED) {
            log.warn("Recurring payment failed for renewal: {} (category: {})", occurrenceRef, payResult.getFailureCategory());
            renewal.setFailureCategory(payResult.getFailureCategory() != null ? payResult.getFailureCategory() : RenewalFailureCategory.PROVIDER_DECLINED);
            renewal.setFailureReason(payResult.getFailureReason() != null ? payResult.getFailureReason() : "Payment charge declined");

            int maxAttempts = 3;
            if (renewal.getAttemptCount() < maxAttempts) {
                renewal.setStatus(RenewalStatus.FAILED_RETRYABLE);
                renewal.setNextRetryAt(now.plusDays(renewal.getAttemptCount()));
            } else {
                renewal.setStatus(RenewalStatus.FAILED_FINAL);
            }
            renewal.setLockedUntil(null);
            renewal = renewalRepository.save(renewal);
            handleFailedPaymentGracePeriod(sub, renewal.getFailureReason());
            if (paymentRecoveryService != null) {
                try {
                    paymentRecoveryService.createOrUpdateRecoveryCase(
                            sub.getId(), renewal.getFailureCategory(), renewal.getFailureReason(),
                            renewal.getAmount(), renewal.getCurrency(), occurrenceRef, null, null, payResult.getProviderPaymentId()
                    );
                } catch (Exception ex) {
                    log.warn("Failed to create recovery case for decline: {}", ex.getMessage());
                }
            }
            return renewal;
        }

        // 9. Payment Succeeded & Verified -> Finalize Renewal
        log.info("Recurring payment verified successfully for renewal: {}. Finalizing period advancement.", occurrenceRef);

        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .transactionNo("TXN-REN-" + System.currentTimeMillis())
                .billingAccountId(sub.getBillingAccountId())
                .subscriptionId(sub.getId())
                .customerId(sub.getCompanyId() != null ? sub.getCompanyId() : (sub.getUserId() != null ? sub.getUserId() : 1L))
                .customerType(sub.getSubscriberType() != null ? sub.getSubscriberType() : PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_RENEWAL)
                .planId(renewal.getPlanId())
                .amount(renewal.getAmount())
                .currency(renewal.getCurrency())
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId(payResult.getProviderOrderId())
                .providerPaymentId(payResult.getProviderPaymentId())
                .status(TransactionStatus.SUCCEEDED)
                .verificationOutcome("VERIFIED_SUCCESS")
                .verificationMethod("HMAC_SHA256")
                .createdAt(now)
                .build();

        PaymentTransactionEntity savedTx = transactionRepository.save(tx);

        // Handle scheduled plan change
        if (sub.getPendingPlanId() != null) {
            log.info("Applying scheduled plan change for subId: {} from plan {} to {}",
                    sub.getId(), sub.getPlanId(), sub.getPendingPlanId());
            sub.setPlanId(sub.getPendingPlanId());
            sub.setPlanVersionId(sub.getPendingPlanVersionId());
            sub.setCurrentPrice(renewal.getAmount());
            sub.setPendingPlanId(null);
            sub.setPendingPlanVersionId(null);
            sub.setPendingPlanChangeOperationId(null);
            sub.setPendingPlanEffectiveDate(null);

            if (entitlementProvisioningService != null) {
                try {
                    entitlementProvisioningService.onSubscriptionUpgradedOrDowngraded(sub, sub.getPlanId(), sub.getPlanVersionId(), occurrenceRef);
                } catch (Exception ex) {
                    log.warn("Failed to notify entitlement service of plan change: {}", ex.getMessage());
                }
            }
        }

        // Advance Billing Period
        sub.setCurrentPeriodStart(periodStart);
        sub.setCurrentPeriodEnd(periodEnd);
        sub.setRenewalDate(now);
        sub.setNextBillingDate(periodEnd);
        sub.setLastSuccessfulRenewalDate(now);
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setPaymentStatus("PAID");
        sub.setGracePeriodEndDate(null);
        sub.setRetryCount(0);

        SubscriptionEntity updatedSub = subscriptionRepository.save(sub);

        // Extend Entitlements via Module 16
        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionRenewed(updatedSub, periodEnd, occurrenceRef);
            } catch (Exception ex) {
                log.warn("Failed to extend entitlements on renewal: {}", ex.getMessage());
            }
        }

        // Generate Invoice
        if (superAdminBillingService != null) {
            try {
                superAdminBillingService.generateInvoice(savedTx);
            } catch (Exception ex) {
                log.warn("Failed to generate invoice for renewed transaction: {}", ex.getMessage());
            }
        }

        // Dispatch Notification
        if (notificationService != null) {
            try {
                notificationService.sendRenewalConfirmationNotification(updatedSub, savedTx);
            } catch (Exception ex) {
                log.warn("Failed to dispatch renewal notification: {}", ex.getMessage());
            }
        }

        // Mark Renewal COMPLETED
        renewal.setStatus(RenewalStatus.COMPLETED);
        renewal.setPaymentTransactionId(savedTx.getId());
        renewal.setProviderOrderId(payResult.getProviderOrderId());
        renewal.setProviderPaymentId(payResult.getProviderPaymentId());
        renewal.setCompletedAt(now);
        renewal.setLockedBy(null);
        renewal.setLockedUntil(null);

        return renewalRepository.save(renewal);
    }

    @Override
    @Transactional
    public SubscriptionRenewalEntity retryFailedRenewal(Long renewalId, String actorEmail) {
        SubscriptionRenewalEntity renewal = renewalRepository.findById(renewalId)
                .orElseThrow(() -> new IllegalArgumentException("Renewal record not found: " + renewalId));

        if (renewal.getStatus() == RenewalStatus.COMPLETED) {
            return renewal;
        }

        renewal.setStatus(RenewalStatus.SCHEDULED);
        renewal.setLockedBy(null);
        renewal.setLockedUntil(null);
        renewalRepository.save(renewal);

        SubscriptionEntity sub = subscriptionRepository.findById(renewal.getSubscriptionId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + renewal.getSubscriptionId()));

        return processSingleRenewal(sub, actorEmail);
    }

    @Override
    @Transactional
    public SubscriptionRenewalEntity manualReconcile(Long renewalId, RenewalManualReconcileRequest request, String actorEmail) {
        SubscriptionRenewalEntity renewal = renewalRepository.findById(renewalId)
                .orElseThrow(() -> new IllegalArgumentException("Renewal record not found: " + renewalId));

        String action = request.getAction() != null ? request.getAction().toUpperCase() : "";
        log.info("Super admin {} manually reconciling renewal {} with action: {}", actorEmail, renewalId, action);

        LocalDateTime now = LocalDateTime.now();

        if ("ALLOW_RETRY".equals(action)) {
            renewal.setStatus(RenewalStatus.FAILED_RETRYABLE);
            renewal.setNextRetryAt(now);
            renewal.setReconciliationStatus("RETRY_AUTHORIZED");
            renewal.setReconciliationNotes("Retry authorized by " + actorEmail + ": " + request.getNotes());
            renewal.setLockedBy(null);
            renewal.setLockedUntil(null);
            return renewalRepository.save(renewal);
        }

        if ("RESOLVE_SUCCESS".equals(action)) {
            String payId = request.getProviderPaymentId() != null ? request.getProviderPaymentId() : "pay_manual_rec_" + System.currentTimeMillis();
            renewal.setProviderPaymentId(payId);
            renewal.setStatus(RenewalStatus.COMPLETED);
            renewal.setCompletedAt(now);
            renewal.setReconciliationStatus("RESOLVED_MANUAL_SUCCESS");
            renewal.setReconciliationNotes("Marked verified success by " + actorEmail + ": " + request.getNotes());
            renewal.setLockedBy(null);
            renewal.setLockedUntil(null);

            // Advance subscription
            SubscriptionEntity sub = subscriptionRepository.findById(renewal.getSubscriptionId()).orElse(null);
            if (sub != null) {
                sub.setCurrentPeriodStart(renewal.getPeriodStart());
                sub.setCurrentPeriodEnd(renewal.getPeriodEnd());
                sub.setRenewalDate(now);
                sub.setNextBillingDate(renewal.getPeriodEnd());
                sub.setStatus(SubscriptionStatus.ACTIVE);
                sub.setPaymentStatus("PAID");
                sub.setGracePeriodEndDate(null);
                subscriptionRepository.save(sub);

                if (entitlementProvisioningService != null) {
                    try {
                        entitlementProvisioningService.onSubscriptionRenewed(sub, renewal.getPeriodEnd(), renewal.getRenewalOccurrenceRef());
                    } catch (Exception ignored) {}
                }
            }

            return renewalRepository.save(renewal);
        }

        if ("TERMINATE_FAILURE".equals(action)) {
            renewal.setStatus(RenewalStatus.FAILED_FINAL);
            renewal.setReconciliationStatus("TERMINATED_FAILURE");
            renewal.setReconciliationNotes("Terminated as failure by " + actorEmail + ": " + request.getNotes());
            renewal.setLockedBy(null);
            renewal.setLockedUntil(null);

            SubscriptionEntity sub = subscriptionRepository.findById(renewal.getSubscriptionId()).orElse(null);
            if (sub != null) {
                sub.setStatus(SubscriptionStatus.PAST_DUE);
                sub.setPaymentStatus("UNPAID");
                subscriptionRepository.save(sub);
            }

            return renewalRepository.save(renewal);
        }

        throw new IllegalArgumentException("Unknown reconciliation action: " + action + ". Supported: ALLOW_RETRY, RESOLVE_SUCCESS, TERMINATE_FAILURE");
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerRenewalSummaryDto getCustomerRenewalSummary(Long billingAccountId) {
        List<SubscriptionEntity> subs = subscriptionRepository.findByBillingAccountId(billingAccountId);
        SubscriptionEntity activeSub = subs.stream()
                .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE ||
                             s.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD ||
                             s.getStatus() == SubscriptionStatus.TRIALING)
                .findFirst()
                .orElse(subs.isEmpty() ? null : subs.get(0));

        if (activeSub == null) {
            return CustomerRenewalSummaryDto.builder()
                    .billingAccountId(billingAccountId)
                    .status(SubscriptionStatus.CANCELED)
                    .build();
        }

        RenewalPricingSnapshot price = pricingService.calculateRenewalPrice(activeSub, null, null);

        return CustomerRenewalSummaryDto.builder()
                .subscriptionId(activeSub.getId())
                .billingAccountId(billingAccountId)
                .status(activeSub.getStatus())
                .planName(price.getPlanCode())
                .planCode(price.getPlanCode())
                .renewalAmount(price.getFinalAmount())
                .currency(price.getCurrency())
                .currentPeriodStart(activeSub.getCurrentPeriodStart())
                .currentPeriodEnd(activeSub.getCurrentPeriodEnd())
                .nextBillingDate(activeSub.getNextBillingDate())
                .autoRenew(activeSub.getAutoRenew())
                .paymentRequired(activeSub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD || "FAILED_RETRYING".equals(activeSub.getPaymentStatus()))
                .inGracePeriod(activeSub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD)
                .gracePeriodEndDate(activeSub.getGracePeriodEndDate())
                .recurringConsentStatus(activeSub.getRecurringConsentStatus())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionRenewalEntity> getSubscriptionRenewals(Long subscriptionId) {
        return renewalRepository.findBySubscriptionIdOrderByScheduledRenewalTimeDesc(subscriptionId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionRenewalEntity> filterRenewals(RenewalStatus status, Long subId, Long accountId, Pageable pageable) {
        return renewalRepository.filterRenewals(status, subId, accountId, pageable != null ? pageable : PageRequest.of(0, 50));
    }

    @Override
    @Transactional
    public int reclaimAbandonedLeases() {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionRenewalEntity> abandoned = renewalRepository.findAbandonedProcessingLeases(now);
        for (SubscriptionRenewalEntity r : abandoned) {
            log.warn("Reclaiming abandoned renewal lease for occurrence: {} (stale lockedBy: {})",
                    r.getRenewalOccurrenceRef(), r.getLockedBy());
            r.setStatus(RenewalStatus.FAILED_RETRYABLE);
            r.setNextRetryAt(now);
            r.setLockedBy(null);
            r.setLockedUntil(null);
            renewalRepository.save(r);
        }
        return abandoned.size();
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private void expireNonRenewingSubscription(SubscriptionEntity sub, String reason, String actor) {
        log.info("Expiring non-renewing subscription subId: {}, reason: {}", sub.getId(), reason);
        if (lifecycleService != null) {
            try {
                lifecycleService.expire(sub.getId(), reason, actor);
                return;
            } catch (Exception ex) {
                log.warn("Lifecycle service expiration threw exception: {}", ex.getMessage());
            }
        }
        sub.setStatus(SubscriptionStatus.EXPIRED);
        sub.setPaymentStatus("EXPIRED");
        subscriptionRepository.save(sub);
    }

    private void handleFailedPaymentGracePeriod(SubscriptionEntity sub, String reason) {
        LocalDateTime now = LocalDateTime.now();
        int retries = (sub.getRetryCount() != null ? sub.getRetryCount() : 0) + 1;
        sub.setRetryCount(retries);

        Optional<BillingSettingEntity> graceSetting = settingRepository.findBySettingKey("default_grace_period");
        int graceDays = graceSetting.map(s -> {
            try { return Integer.parseInt(s.getSettingValue()); } catch (Exception e) { return 7; }
        }).orElse(7);

        if (sub.getGracePeriodEndDate() == null) {
            sub.setGracePeriodEndDate(now.plusDays(graceDays));
        }

        if (now.isAfter(sub.getGracePeriodEndDate()) || retries >= 3) {
            sub.setStatus(SubscriptionStatus.PAST_DUE);
            sub.setPaymentStatus("UNPAID");
        } else {
            sub.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);
            sub.setPaymentStatus("FAILED_RETRYING");
        }

        SubscriptionEntity updated = subscriptionRepository.save(sub);

        if (notificationService != null) {
            try {
                notificationService.sendRenewalFailedNotification(updated, reason);
            } catch (Exception ignored) {}
        }
    }
}
