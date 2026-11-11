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
import org.springframework.beans.factory.annotation.Value;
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

    @Value("${billing.renewal.scheduler.batch-size:200}")
    private int renewalSweepBatchSize = 200;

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

    /**
     * Invoke each renewal through the Spring transaction proxy. The batch runner
     * intentionally has no transaction so one subscription's failure cannot roll
     * back other completed renewals in the same scheduled batch.
     */
    @Autowired(required = false)
    @Lazy
    private SubscriptionRenewalService renewalServiceProxy;

    // Setter methods for test injection
    public void setNotificationService(BillingNotificationService s) { this.notificationService = s; }
    public void setLifecycleService(SubscriptionLifecycleService s) { this.lifecycleService = s; }
    public void setEntitlementProvisioningService(EntitlementProvisioningService s) { this.entitlementProvisioningService = s; }
    public void setSuperAdminBillingService(SuperAdminBillingService s) { this.superAdminBillingService = s; }
    public void setIdempotencyService(IdempotencyService s) { this.idempotencyService = s; }
    public void setPaymentRecoveryService(com.hyrrapp.modules.billing.dunning.PaymentRecoveryService s) { this.paymentRecoveryService = s; }

    @Override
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

        int totalScanned = 0;
        int renewed = 0;
        int failed = 0;
        int paymentRequired = 0;
        int expiredOrCancelled = 0;
        int detailsOmitted = 0;
        List<String> details = new ArrayList<>();
        int batchSize = Math.max(1, Math.min(renewalSweepBatchSize, 1000));
        Long cursor = 0L;

        while (true) {
            List<SubscriptionEntity> dueBatch = subscriptionRepository.findDueRenewalSweepBatch(
                    now, eligibleStatuses, cursor, PageRequest.of(0, batchSize));
            if (dueBatch.isEmpty()) break;

            for (SubscriptionEntity sub : dueBatch) {
                cursor = sub.getId();
                totalScanned++;
                try {
                    RenewalEligibilityResult eval = eligibilityService.evaluateEligibility(sub, now);
                    if (eval.getAction() == RenewalEligibilityResult.EligibilityAction.EXPIRE_CANCELLED ||
                        eval.getAction() == RenewalEligibilityResult.EligibilityAction.EXPIRE_NON_RENEWING) {
                        expireNonRenewingSubscription(sub, eval.getReason(), worker);
                        expiredOrCancelled++;
                        detailsOmitted = appendDetail(details, detailsOmitted,
                                "Subscription " + sub.getId() + " expired: " + eval.getReason());
                        continue;
                    }

                    if (!eval.isEligible()) continue;

                    SubscriptionRenewalEntity record = renewalServiceProxy != null
                            ? renewalServiceProxy.processSingleRenewal(sub, worker)
                            : processSingleRenewal(sub, worker);
                    if (record != null) {
                        if (record.getStatus() == RenewalStatus.COMPLETED) {
                            renewed++;
                            detailsOmitted = appendDetail(details, detailsOmitted,
                                    "Subscription " + sub.getId() + " renewed successfully (Ref: " + record.getRenewalOccurrenceRef() + ")");
                        } else if (record.getStatus() == RenewalStatus.PAYMENT_REQUIRED) {
                            paymentRequired++;
                            detailsOmitted = appendDetail(details, detailsOmitted,
                                    "Subscription " + sub.getId() + " requires customer payment");
                        } else {
                            failed++;
                            detailsOmitted = appendDetail(details, detailsOmitted,
                                    "Subscription " + sub.getId() + " renewal " + record.getStatus() + ": " + record.getFailureReason());
                        }
                    }
                } catch (Exception e) {
                    log.error("Unhandled error processing renewal for subId: {}", sub.getId(), e);
                    failed++;
                    detailsOmitted = appendDetail(details, detailsOmitted,
                            "Subscription " + sub.getId() + " failed with error: " + e.getMessage());
                }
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
                .detailsOmitted(detailsOmitted)
                .details(details)
                .build();
    }

    private int appendDetail(List<String> details, int omitted, String detail) {
        if (details.size() < 1000) {
            details.add(detail);
            return omitted;
        }
        return omitted + 1;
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
        validateRenewalSubject(sub);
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
            assertOccurrenceMatchesSubscription(existing, sub, periodStart, periodEnd);
            if (existing.getStatus() == RenewalStatus.COMPLETED) {
                log.info("Renewal occurrence {} already COMPLETED. Returning idempotently.", occurrenceRef);
                return existing;
            }
            if (existing.getStatus() == RenewalStatus.PROCESSING && existing.isLocked(now)) {
                log.warn("Renewal occurrence {} is currently locked by worker: {}", occurrenceRef, existing.getLockedBy());
                return existing;
            }
            if (existing.getStatus() == RenewalStatus.PAYMENT_PENDING
                    || existing.getStatus() == RenewalStatus.OUTCOME_UNKNOWN
                    || existing.getStatus() == RenewalStatus.RECONCILIATION_REQUIRED
                    || existing.getStatus() == RenewalStatus.PAYMENT_REQUIRED) {
                log.warn("Renewal occurrence {} has an unresolved provider/customer outcome ({}); refusing another charge",
                        occurrenceRef, existing.getStatus());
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
        validateRenewalPrice(priceSnapshot);

        // 5. Initialize or claim renewal occurrence
        SubscriptionRenewalEntity renewal = existingOpt.orElseGet(() -> SubscriptionRenewalEntity.builder()
                .subscriptionId(sub.getId())
                // A renewal must remain attached to the subscription's real billing
                // account. Never substitute a shared/default account for missing data.
                .billingAccountId(sub.getBillingAccountId())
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
        renewal.setIdempotencyKey(occurrenceRef + "-att-" + renewal.getAttemptCount());
        renewal.setMandateId(sub.getRecurringMandateId());
        renewal.setPaymentMethodToken(sub.getStoredPaymentMethodId());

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
                .idempotencyKey(renewal.getIdempotencyKey())
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .build();

        RecurringPaymentResult payResult = recurringPaymentService.executeRecurringCharge(payReq);
        if (payResult == null) {
            // A missing adapter result cannot prove that the provider did not debit
            // the customer. Quarantine this occurrence instead of retrying it.
            payResult = RecurringPaymentResult.builder()
                    .provider(renewal.getProvider())
                    .status(PaymentNormalizedStatus.ORDER_PENDING)
                    .timeoutOrUnknown(true)
                    .failureCategory(RenewalFailureCategory.PROVIDER_TIMEOUT)
                    .failureReason("Payment provider returned no outcome; reconciliation is required")
                    .build();
        }

        // 8. Handle Payment Outcomes
        if (isUnresolvedProviderOutcome(payResult)) {
            payResult.setTimeoutOrUnknown(true);
            log.warn("Payment outcome unknown / timed out for renewal: {}", occurrenceRef);
            renewal.setStatus(RenewalStatus.OUTCOME_UNKNOWN);
            renewal.setReconciliationStatus("RECONCILIATION_REQUIRED");
            renewal.setFailureCategory(RenewalFailureCategory.PROVIDER_TIMEOUT);
            renewal.setFailureReason(payResult.getFailureReason() != null
                    ? payResult.getFailureReason()
                    : "Provider outcome is unknown before authoritative confirmation");
            renewal.setLockedUntil(null);
            if (payResult.getProviderOrderId() != null && !payResult.getProviderOrderId().isBlank()) {
                PaymentTransactionEntity pendingTx = createPendingRenewalTransaction(renewal, sub, payResult,
                        "PROVIDER_OUTCOME_UNKNOWN", "PROVIDER_API");
                renewal.setPaymentTransactionId(pendingTx.getId());
                renewal.setProviderOrderId(payResult.getProviderOrderId());
                renewal.setProviderPaymentId(payResult.getProviderPaymentId());
            }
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

        if (payResult.getStatus() == PaymentNormalizedStatus.AUTHORIZED) {
            if (!isValidProviderPaymentResult(payResult, renewal)) {
                renewal.setStatus(RenewalStatus.RECONCILIATION_REQUIRED);
                renewal.setReconciliationStatus("PROVIDER_AUTHORIZATION_INVALID");
                renewal.setFailureCategory(RenewalFailureCategory.UNVERIFIED_PAYMENT);
                renewal.setFailureReason("Provider authorization did not include complete matching payment evidence");
                renewal.setLockedBy(null);
                renewal.setLockedUntil(null);
                return renewalRepository.save(renewal);
            }
            // Authorization is not collection. Keep the renewal and subscription
            // period unchanged until a captured-payment webhook confirms settlement.
            PaymentTransactionEntity pendingTx = createPendingRenewalTransaction(renewal, sub, payResult,
                    "PROVIDER_AUTHORIZED_PENDING_CAPTURE", "PROVIDER_API");
            renewal.setStatus(RenewalStatus.PAYMENT_PENDING);
            renewal.setPaymentTransactionId(pendingTx.getId());
            renewal.setProviderOrderId(payResult.getProviderOrderId());
            renewal.setProviderPaymentId(payResult.getProviderPaymentId());
            renewal.setFailureReason("Payment is authorized and awaiting provider capture confirmation");
            renewal.setLockedBy(null);
            renewal.setLockedUntil(null);
            renewal = renewalRepository.save(renewal);
            handleFailedPaymentGracePeriod(sub, "Recurring payment authorization is awaiting capture confirmation");
            return renewal;
        }

        if (payResult.getStatus() != PaymentNormalizedStatus.SUCCEEDED) {
            log.warn("Recurring payment failed for renewal: {} (category: {})", occurrenceRef, payResult.getFailureCategory());
            renewal.setFailureCategory(payResult.getFailureCategory() != null ? payResult.getFailureCategory() : RenewalFailureCategory.PROVIDER_DECLINED);
            renewal.setFailureReason(payResult.getFailureReason() != null ? payResult.getFailureReason() : "Payment charge declined");

            int maxAttempts = 3;
            boolean definitiveRetryableDecline = payResult.getFailureCategory() == RenewalFailureCategory.PROVIDER_DECLINED
                    || payResult.getFailureCategory() == RenewalFailureCategory.INSUFFICIENT_FUNDS;
            if (definitiveRetryableDecline && renewal.getAttemptCount() < maxAttempts) {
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

        if (!isValidProviderPaymentResult(payResult, renewal)) {
            renewal.setStatus(RenewalStatus.RECONCILIATION_REQUIRED);
            renewal.setReconciliationStatus("PROVIDER_RESULT_INVALID");
            renewal.setFailureCategory(RenewalFailureCategory.UNVERIFIED_PAYMENT);
            renewal.setFailureReason("Provider did not return a complete, matching captured payment result");
            renewal.setLockedBy(null);
            renewal.setLockedUntil(null);
            return renewalRepository.save(renewal);
        }

        return finalizeSuccessfulRenewal(renewal, sub, payResult, periodStart, periodEnd, occurrenceRef, now, null);
    }

    private void validateRenewalSubject(SubscriptionEntity subscription) {
        if (subscription == null || subscription.getId() == null) {
            throw new IllegalArgumentException("A persisted subscription is required for renewal");
        }
        boolean hasCompany = subscription.getCompanyId() != null;
        boolean hasUser = subscription.getUserId() != null;
        if (hasCompany == hasUser) {
            throw new IllegalStateException("Renewal blocked: subscription must have exactly one company or user owner");
        }
        if (subscription.getBillingAccountId() == null || subscription.getBillingAccountId() <= 0) {
            throw new IllegalStateException("Renewal blocked: subscription has no valid billing account");
        }
    }

    private void assertOccurrenceMatchesSubscription(SubscriptionRenewalEntity renewal,
                                                      SubscriptionEntity subscription,
                                                      LocalDateTime periodStart,
                                                      LocalDateTime periodEnd) {
        if (!java.util.Objects.equals(renewal.getSubscriptionId(), subscription.getId())
                || !java.util.Objects.equals(renewal.getBillingAccountId(), subscription.getBillingAccountId())
                || renewal.getPeriodStart() == null || !renewal.getPeriodStart().isEqual(periodStart)
                || renewal.getPeriodEnd() == null || !renewal.getPeriodEnd().isEqual(periodEnd)) {
            throw new IllegalStateException("Renewal occurrence does not match the subscription billing account and period; reconciliation is required");
        }
    }

    private void validateRenewalPrice(RenewalPricingSnapshot snapshot) {
        if (snapshot == null || snapshot.getFinalAmount() == null
                || snapshot.getFinalAmount().compareTo(BigDecimal.ZERO) <= 0
                || snapshot.getPlanId() == null
                || snapshot.getBillingInterval() == null
                || snapshot.getCurrency() == null || snapshot.getCurrency().isBlank()) {
            throw new IllegalStateException("Renewal blocked: authoritative pricing snapshot is incomplete or invalid");
        }
    }

    private boolean isUnresolvedProviderOutcome(RecurringPaymentResult result) {
        if (result == null || result.isTimeoutOrUnknown() || result.getStatus() == null) {
            return true;
        }
        return result.getStatus() == PaymentNormalizedStatus.CREATED
                || result.getStatus() == PaymentNormalizedStatus.ORDER_PENDING
                || result.getStatus() == PaymentNormalizedStatus.PENDING
                || result.getStatus() == PaymentNormalizedStatus.REFUND_PENDING
                || result.getStatus() == PaymentNormalizedStatus.PARTIALLY_REFUNDED
                || result.getStatus() == PaymentNormalizedStatus.REFUNDED;
    }

    @Override
    @Transactional
    public boolean confirmCapturedRenewalPayment(Long paymentTransactionId, String eventId) {
        if (paymentTransactionId == null || eventId == null || eventId.isBlank()) return false;
        // Lock in the same order as webhook processing (transaction, then renewal)
        // so concurrent webhook and recovery work cannot deadlock.
        PaymentTransactionEntity tx = transactionRepository.findByIdForUpdate(paymentTransactionId)
                .orElseThrow(() -> new IllegalStateException("Renewal payment transaction disappeared: " + paymentTransactionId));
        SubscriptionRenewalEntity renewal = renewalRepository.findByPaymentTransactionIdForUpdate(paymentTransactionId).orElse(null);
        if (renewal == null) return false;
        if (renewal.getStatus() == RenewalStatus.COMPLETED) return true;
        if (renewal.getStatus() != RenewalStatus.PAYMENT_PENDING
                && renewal.getStatus() != RenewalStatus.OUTCOME_UNKNOWN
                && renewal.getStatus() != RenewalStatus.RECONCILIATION_REQUIRED) {
            log.warn("Captured payment {} is linked to renewal {} in unexpected state {}", paymentTransactionId,
                    renewal.getId(), renewal.getStatus());
            return false;
        }

        if (tx.getStatus() != TransactionStatus.SUCCEEDED
                || tx.getTransactionType() != TransactionType.SUBSCRIPTION_RENEWAL
                || !isMatchingCapturedTransaction(tx, renewal)) {
            throw new IllegalStateException("Renewal transaction must be provider-confirmed and match the pending renewal before period advancement");
        }
        SubscriptionEntity sub = subscriptionRepository.findByIdForUpdate(renewal.getSubscriptionId())
                .orElseThrow(() -> new IllegalStateException("Subscription not found for renewal " + renewal.getId()));
        LocalDateTime now = LocalDateTime.now();
        RecurringPaymentResult captured = RecurringPaymentResult.builder()
                .provider(tx.getProvider())
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(tx.getProviderPaymentId())
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .status(PaymentNormalizedStatus.SUCCEEDED)
                .signatureVerified(true)
                .build();
        finalizeSuccessfulRenewal(renewal, sub, captured, renewal.getPeriodStart(), renewal.getPeriodEnd(),
                renewal.getRenewalOccurrenceRef(), now, tx);
        return true;
    }

    private boolean isValidProviderPaymentResult(RecurringPaymentResult result, SubscriptionRenewalEntity renewal) {
        return result != null
                && (result.getStatus() == PaymentNormalizedStatus.SUCCEEDED
                    || result.getStatus() == PaymentNormalizedStatus.AUTHORIZED)
                && result.isSignatureVerified()
                && result.getProvider() == renewal.getProvider()
                && result.getProviderOrderId() != null && !result.getProviderOrderId().isBlank()
                && result.getProviderPaymentId() != null && !result.getProviderPaymentId().isBlank()
                && result.getAmount() != null && result.getAmount().compareTo(renewal.getAmount()) == 0
                && result.getCurrency() != null && result.getCurrency().equalsIgnoreCase(renewal.getCurrency());
    }

    private boolean isMatchingCapturedTransaction(PaymentTransactionEntity tx, SubscriptionRenewalEntity renewal) {
        return tx.getSubscriptionId() != null && tx.getSubscriptionId().equals(renewal.getSubscriptionId())
                && tx.getProvider() == renewal.getProvider()
                && tx.getBillingAccountId() != null && tx.getBillingAccountId().equals(renewal.getBillingAccountId())
                && tx.getAmount() != null && tx.getAmount().compareTo(renewal.getAmount()) == 0
                && tx.getCurrency() != null && tx.getCurrency().equalsIgnoreCase(renewal.getCurrency())
                && tx.getProviderOrderId() != null && tx.getProviderOrderId().equals(renewal.getProviderOrderId())
                && tx.getProviderPaymentId() != null
                && (renewal.getProviderPaymentId() == null || tx.getProviderPaymentId().equals(renewal.getProviderPaymentId()))
                && "VERIFIED_SUCCESS".equals(tx.getVerificationOutcome());
    }

    private PaymentTransactionEntity createPendingRenewalTransaction(SubscriptionRenewalEntity renewal, SubscriptionEntity sub,
            RecurringPaymentResult result, String verificationOutcome, String verificationMethod) {
        Long customerId = sub.getCompanyId() != null ? sub.getCompanyId()
                : (sub.getUserId() != null ? sub.getUserId() : renewal.getBillingAccountId());
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .transactionNo("TXN-REN-" + java.util.UUID.randomUUID())
                .billingAccountId(renewal.getBillingAccountId())
                .subscriptionId(renewal.getSubscriptionId())
                .customerId(customerId)
                .customerType(sub.getSubscriberType() != null ? sub.getSubscriberType() : PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_RENEWAL)
                .planId(renewal.getPlanId())
                .amount(renewal.getAmount())
                .currency(renewal.getCurrency())
                .provider(result.getProvider() != null ? result.getProvider() : renewal.getProvider())
                .providerOrderId(result.getProviderOrderId())
                .providerPaymentId(result.getProviderPaymentId())
                .status(TransactionStatus.PENDING)
                .verificationOutcome(verificationOutcome)
                .verificationMethod(verificationMethod)
                .createdAt(LocalDateTime.now())
                .build();
        return transactionRepository.save(tx);
    }

    private SubscriptionRenewalEntity finalizeSuccessfulRenewal(SubscriptionRenewalEntity renewal,
            SubscriptionEntity sub, RecurringPaymentResult payResult, LocalDateTime periodStart,
            LocalDateTime periodEnd, String occurrenceRef, LocalDateTime now, PaymentTransactionEntity existingTx) {
        log.info("Provider-confirmed payment for renewal {}. Finalizing billing period.", occurrenceRef);
        PaymentTransactionEntity tx = existingTx;
        if (tx == null) {
            tx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-REN-" + java.util.UUID.randomUUID())
                    .billingAccountId(sub.getBillingAccountId())
                    .subscriptionId(sub.getId())
                    .customerId(sub.getCompanyId() != null ? sub.getCompanyId() : sub.getUserId())
                    .customerType(sub.getSubscriberType() != null ? sub.getSubscriberType() : PlanAudience.COMPANY)
                    .transactionType(TransactionType.SUBSCRIPTION_RENEWAL)
                    .planId(renewal.getPlanId())
                    .amount(renewal.getAmount())
                    .currency(renewal.getCurrency())
                    .provider(payResult.getProvider())
                    .providerOrderId(payResult.getProviderOrderId())
                    .providerPaymentId(payResult.getProviderPaymentId())
                    .status(TransactionStatus.SUCCEEDED)
                    .verificationOutcome("VERIFIED_SUCCESS")
                    .verificationMethod("PROVIDER_CAPTURE")
                    .verifiedAt(now)
                    .verifiedBy("recurring-provider-api")
                    .createdAt(now)
                    .build();
            tx = transactionRepository.save(tx);
        }
        final PaymentTransactionEntity savedTx = tx;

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
        SubscriptionRenewalEntity observed = renewalRepository.findById(renewalId)
                .orElseThrow(() -> new IllegalArgumentException("Renewal record not found: " + renewalId));
        PaymentTransactionEntity linkedTransaction = null;
        if (observed.getPaymentTransactionId() != null) {
            linkedTransaction = transactionRepository.findByIdForUpdate(observed.getPaymentTransactionId())
                    .orElseThrow(() -> new IllegalStateException("Linked renewal payment transaction was not found"));
        }

        // Preserve the global webhook lock order: payment transaction, renewal, then subscription.
        SubscriptionRenewalEntity renewal = renewalRepository.findByIdForUpdate(renewalId)
                .orElseThrow(() -> new IllegalArgumentException("Renewal record not found: " + renewalId));
        if (!java.util.Objects.equals(observed.getPaymentTransactionId(), renewal.getPaymentTransactionId())) {
            throw new IllegalStateException("Renewal payment evidence changed while retry was being claimed; reload and reconcile first");
        }
        if (renewal.getStatus() != RenewalStatus.FAILED_RETRYABLE) {
            throw new IllegalStateException("Only a confirmed retryable renewal failure can be retried; current status is " + renewal.getStatus());
        }
        if (linkedTransaction != null && (linkedTransaction.getStatus() != TransactionStatus.FAILED
                || linkedTransaction.getTransactionType() != TransactionType.SUBSCRIPTION_RENEWAL
                || linkedTransaction.getProvider() != renewal.getProvider()
                || !java.util.Objects.equals(linkedTransaction.getSubscriptionId(), renewal.getSubscriptionId())
                || !java.util.Objects.equals(linkedTransaction.getBillingAccountId(), renewal.getBillingAccountId())
                || linkedTransaction.getAmount() == null || linkedTransaction.getAmount().compareTo(renewal.getAmount()) != 0
                || linkedTransaction.getCurrency() == null || !linkedTransaction.getCurrency().equalsIgnoreCase(renewal.getCurrency()))) {
            throw new IllegalStateException("Retry is blocked because linked provider transaction is not a matching confirmed failure");
        }

        SubscriptionEntity sub = subscriptionRepository.findByIdForUpdate(renewal.getSubscriptionId())
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + renewal.getSubscriptionId()));
        LocalDateTime anchoredPeriodStart = sub.getEffectiveCurrentPeriodEnd();
        if (anchoredPeriodStart == null || renewal.getPeriodStart() == null || renewal.getPeriodEnd() == null
                || !anchoredPeriodStart.isEqual(renewal.getPeriodStart())) {
            throw new IllegalStateException("Retry is blocked because the subscription no longer has the failed renewal's billing-period anchor");
        }
        LocalDateTime expectedPeriodEnd = scheduleCalculator.calculateNextPeriodEnd(
                anchoredPeriodStart, sub.getEffectiveAnchorDay(), sub.getEffectiveIntervalUnit(), sub.getEffectiveIntervalCount());
        String expectedOccurrenceRef = "REN-" + sub.getId() + "-" + anchoredPeriodStart.toLocalDate()
                + "-" + expectedPeriodEnd.toLocalDate();
        if (!expectedPeriodEnd.isEqual(renewal.getPeriodEnd())
                || !expectedOccurrenceRef.equals(renewal.getRenewalOccurrenceRef())) {
            throw new IllegalStateException("Retry is blocked because this failed renewal no longer matches the subscription's current billing period");
        }
        renewal.setStatus(RenewalStatus.SCHEDULED);
        renewal.setNextRetryAt(null);
        renewal.setLockedBy(null);
        renewal.setLockedUntil(null);
        renewalRepository.save(renewal);

        SubscriptionRenewalEntity retried = processSingleRenewal(sub, actorEmail);
        if (retried == null || !java.util.Objects.equals(retried.getId(), renewal.getId())) {
            throw new IllegalStateException("Retry did not claim the expected renewal occurrence");
        }
        return retried;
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
            if (renewal.getStatus() != RenewalStatus.FAILED_RETRYABLE
                    && renewal.getStatus() != RenewalStatus.FAILED_FINAL) {
                throw new IllegalStateException("Retry is allowed only after a confirmed provider failure; unknown or pending outcomes must be reconciled first");
            }
            if (renewal.getPaymentTransactionId() != null) {
                PaymentTransactionEntity tx = transactionRepository.findByIdForUpdate(renewal.getPaymentTransactionId())
                        .orElseThrow(() -> new IllegalStateException("Linked renewal payment transaction was not found"));
                if (tx.getStatus() != TransactionStatus.FAILED) {
                    throw new IllegalStateException("Retry is blocked until the linked provider transaction is confirmed failed");
                }
            }
            renewal.setStatus(RenewalStatus.FAILED_RETRYABLE);
            renewal.setNextRetryAt(now);
            renewal.setReconciliationStatus("RETRY_AUTHORIZED");
            renewal.setReconciliationNotes("Retry authorized by " + actorEmail + ": " + request.getNotes());
            renewal.setLockedBy(null);
            renewal.setLockedUntil(null);
            return renewalRepository.save(renewal);
        }

        if ("RESOLVE_SUCCESS".equals(action)) {
            if (request.getProviderPaymentId() == null || request.getProviderPaymentId().isBlank()) {
                throw new IllegalArgumentException("Provider payment ID is required; manual success cannot synthesize payment evidence");
            }
            PaymentTransactionEntity tx = transactionRepository.findByProviderPaymentIdForUpdate(request.getProviderPaymentId())
                    .orElseThrow(() -> new IllegalStateException("No provider transaction exists for the supplied payment ID"));
            if (tx.getStatus() != TransactionStatus.SUCCEEDED
                    || tx.getTransactionType() != TransactionType.SUBSCRIPTION_RENEWAL
                    || tx.getSubscriptionId() == null || !tx.getSubscriptionId().equals(renewal.getSubscriptionId())
                    || tx.getAmount() == null || tx.getAmount().compareTo(renewal.getAmount()) != 0
                    || tx.getCurrency() == null || !tx.getCurrency().equalsIgnoreCase(renewal.getCurrency())
                    || tx.getBillingAccountId() == null || !tx.getBillingAccountId().equals(renewal.getBillingAccountId())
                    || !"VERIFIED_SUCCESS".equals(tx.getVerificationOutcome())) {
                throw new IllegalStateException("Existing successful provider transaction does not match this renewal");
            }
            renewal.setStatus(RenewalStatus.PAYMENT_PENDING);
            renewal.setPaymentTransactionId(tx.getId());
            renewal.setProvider(tx.getProvider());
            renewal.setProviderOrderId(tx.getProviderOrderId());
            renewal.setProviderPaymentId(tx.getProviderPaymentId());
            renewal.setReconciliationStatus("VERIFIED_PROVIDER_PAYMENT");
            renewal.setReconciliationNotes("Provider transaction verified by " + actorEmail + ": " + request.getNotes());
            renewal.setLockedBy(null);
            renewal.setLockedUntil(null);
            renewalRepository.save(renewal);
            if (!confirmCapturedRenewalPayment(tx.getId(), "manual-reconcile-" + java.util.UUID.randomUUID())) {
                throw new IllegalStateException("Verified provider transaction could not be applied to renewal");
            }
            return renewalRepository.findById(renewal.getId()).orElseThrow();
        }

        if ("TERMINATE_FAILURE".equals(action)) {
            if (renewal.getStatus() != RenewalStatus.FAILED_RETRYABLE
                    && renewal.getStatus() != RenewalStatus.FAILED_FINAL
                    && renewal.getStatus() != RenewalStatus.PAYMENT_REQUIRED) {
                throw new IllegalStateException("An unknown or pending provider outcome cannot be terminated as a confirmed payment failure");
            }
            if (renewal.getPaymentTransactionId() != null) {
                PaymentTransactionEntity tx = transactionRepository.findByIdForUpdate(renewal.getPaymentTransactionId())
                        .orElseThrow(() -> new IllegalStateException("Linked renewal payment transaction was not found"));
                if (tx.getStatus() != TransactionStatus.FAILED) {
                    throw new IllegalStateException("Termination is blocked until the linked provider transaction is confirmed failed");
                }
            }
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
    public int reclaimAbandonedLeases() {
        LocalDateTime now = LocalDateTime.now();
        int batchSize = Math.max(1, Math.min(renewalSweepBatchSize, 1000));
        Long cursor = 0L;
        int reclaimed = 0;
        while (true) {
            List<SubscriptionRenewalEntity> abandoned = renewalRepository.findAbandonedProcessingLeaseBatch(
                    now, cursor, PageRequest.of(0, batchSize));
            if (abandoned.isEmpty()) break;

            for (SubscriptionRenewalEntity renewal : abandoned) {
                cursor = renewal.getId();
                log.warn("Reclaiming abandoned renewal lease for occurrence: {} (stale lockedBy: {})",
                        renewal.getRenewalOccurrenceRef(), renewal.getLockedBy());
                // The worker may have reached the provider before it died. A blind
                // retry could debit the customer twice, so reconcile the outcome first.
                renewal.setStatus(RenewalStatus.OUTCOME_UNKNOWN);
                renewal.setReconciliationStatus("RECONCILIATION_REQUIRED");
                renewal.setFailureCategory(RenewalFailureCategory.PROVIDER_TIMEOUT);
                renewal.setFailureReason("Renewal worker lease expired during provider processing; automatic retry is blocked until payment status is reconciled");
                renewal.setLockedBy(null);
                renewal.setLockedUntil(null);
                try {
                    renewalRepository.save(renewal);
                    reclaimed++;
                } catch (Exception ex) {
                    // Each repository save has its own transaction here. A bad row must not
                    // stop the remaining expired leases from being quarantined.
                    log.error("Could not quarantine abandoned renewal occurrence {}. It will be retried on the next sweep.",
                            renewal.getRenewalOccurrenceRef(), ex);
                }
            }
        }
        return reclaimed;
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
