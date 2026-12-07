package com.hyrrapp.modules.billing.lifecycle;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.SubscriptionLifecycleStatusDto;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.dunning.RecoveryStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionLifecycleManagerImpl implements SubscriptionLifecycleManager {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionLifecycleService lifecycleService;
    private final SubscriptionTransitionPolicy transitionPolicy;
    private final SubscriptionCancellationRepository cancellationRepository;
    private final SubscriptionLifecycleEventRepository eventRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentRecoveryCaseRepository recoveryCaseRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private EntitlementProvisioningService entitlementProvisioningService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillingNotificationService notificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService billingOutboxService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.audit.BillingAuditTrailService billingAuditTrailService;

    public void setBillingTransactionalOutboxService(com.hyrrapp.modules.billing.outbox.BillingTransactionalOutboxService s) {
        this.billingOutboxService = s;
    }

    public void setBillingAuditTrailService(com.hyrrapp.modules.billing.audit.BillingAuditTrailService s) {
        this.billingAuditTrailService = s;
    }

    // =========================================================================
    // Customer Operations
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public CustomerLifecycleSummaryDto getCustomerLifecycleSummary(Long customerId, boolean isCompany) {
        SubscriptionEntity sub = resolveActiveCustomerSubscription(customerId, isCompany);
        if (sub == null) {
            return CustomerLifecycleSummaryDto.builder()
                    .status("NONE")
                    .canCancel(false)
                    .canReverseCancellation(false)
                    .hasActiveRecoveryCase(false)
                    .features(List.of())
                    .build();
        }

        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        String planName = planOpt.map(SubscriptionPlanEntity::getName).orElse("Subscription Plan");

        List<String> features = new ArrayList<>();
        if (planOpt.isPresent() && planOpt.get().getFeaturesJson() != null && !planOpt.get().getFeaturesJson().isBlank()) {
            String json = planOpt.get().getFeaturesJson().trim();
            if (json.startsWith("[") && json.endsWith("]")) {
                String clean = json.substring(1, json.length() - 1);
                for (String part : clean.split(",")) {
                    String f = part.trim().replace("\"", "");
                    if (!f.isEmpty()) features.add(f);
                }
            } else {
                features.add(json);
            }
        }
        // Keep features strictly aligned with persisted plan metadata in DB.

        String pendingPlanName = null;
        if (sub.getPendingPlanId() != null) {
            pendingPlanName = planRepository.findById(sub.getPendingPlanId())
                    .map(SubscriptionPlanEntity::getName)
                    .orElse("Pending Plan (" + sub.getPendingPlanId() + ")");
        }

        boolean hasRecovery = false;
        Long recoveryCaseId = null;
        String recoveryStatus = null;
        if (recoveryCaseRepository != null) {
            try {
                Optional<PaymentRecoveryCaseEntity> rcOpt = recoveryCaseRepository
                        .findTopBySubscriptionIdAndStatusInOrderByCreatedAtDesc(
                                sub.getId(),
                                List.of(RecoveryStatus.OPEN, RecoveryStatus.RETRY_SCHEDULED, RecoveryStatus.ACTION_REQUIRED, RecoveryStatus.GRACE_PERIOD)
                        );
                if (rcOpt.isPresent()) {
                    hasRecovery = true;
                    recoveryCaseId = rcOpt.get().getId();
                    recoveryStatus = rcOpt.get().getStatus().name();
                }
            } catch (Exception ex) {
                log.debug("No recovery case repository available or error looking up: {}", ex.getMessage());
            }
        }

        boolean isCancelScheduled = sub.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED;
        boolean isInGracePeriod = sub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD;
        boolean canCancel = sub.getStatus() == SubscriptionStatus.ACTIVE || sub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD;
        boolean canReverse = isCancelScheduled;

        String intervalStr = sub.getBillingInterval() != null
                ? sub.getBillingInterval().name()
                : planOpt.map(p -> p.getBillingInterval().name()).orElse("MONTHLY");

        return CustomerLifecycleSummaryDto.builder()
                .subscriptionId(sub.getId())
                .status(sub.getStatus().name())
                .planId(sub.getPlanId())
                .planName(planName)
                .billingInterval(intervalStr)
                .currentPrice(sub.getCurrentPrice() != null ? sub.getCurrentPrice() : planOpt.map(SubscriptionPlanEntity::getPrice).orElse(BigDecimal.ZERO))
                .currency(sub.getCurrency() != null ? sub.getCurrency() : planOpt.map(SubscriptionPlanEntity::getCurrency).orElse(null))
                .startDate(sub.getStartDate())
                .currentPeriodStart(sub.getEffectiveCurrentPeriodStart())
                .currentPeriodEnd(sub.getEffectiveCurrentPeriodEnd())
                .renewalDate(sub.getRenewalDate() != null ? sub.getRenewalDate() : sub.getNextBillingDate())
                .nextBillingDate(sub.getNextBillingDate())
                .trialExpirationDate(sub.getTrialExpirationDate())
                .autoRenew(sub.getAutoRenew())
                .isCancelScheduled(isCancelScheduled)
                .scheduledCancellationAt(sub.getScheduledCancellationAt())
                .cancellationEffectiveDate(sub.getCancellationEffectiveDate())
                .gracePeriodEndDate(sub.getGracePeriodEndDate())
                .isInGracePeriod(isInGracePeriod)
                .canCancel(canCancel)
                .canReverseCancellation(canReverse)
                .cancellationReason(sub.getCancellationReason())
                .subscriberType(sub.getSubscriberType() != null ? sub.getSubscriberType().name() : (isCompany ? "COMPANY" : "INDIVIDUAL_USER"))
                .billingAccountId(sub.getBillingAccountId())
                .companyId(sub.getCompanyId())
                .pendingPlanId(sub.getPendingPlanId())
                .pendingPlanName(pendingPlanName)
                .pendingPlanEffectiveDate(sub.getPendingPlanEffectiveDate())
                .hasActiveRecoveryCase(hasRecovery)
                .recoveryCaseId(recoveryCaseId)
                .recoveryStatus(recoveryStatus)
                .features(features)
                .seatCount(sub.getIntervalCount() != null ? sub.getIntervalCount() : 1)
                .maxSeats(isCompany ? 50 : 1)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CancellationPreviewDto previewCustomerCancellation(Long customerId, boolean isCompany) {
        SubscriptionEntity sub = resolveActiveCustomerSubscription(customerId, isCompany);
        if (sub == null) {
            throw new ResourceNotFoundException("No active subscription found to preview cancellation for customer: " + customerId);
        }

        String planName = planRepository.findById(sub.getPlanId())
                .map(SubscriptionPlanEntity::getName)
                .orElse("Current Subscription");

        LocalDateTime effectiveDate = sub.getEffectiveCurrentPeriodEnd() != null
                ? sub.getEffectiveCurrentPeriodEnd()
                : LocalDateTime.now().plusMonths(1);

        String policySummary = String.format(
                "Your %s subscription will remain active with full access to all features until %s. Auto-renewal will be turned off, and your card will not be charged again.",
                planName,
                effectiveDate.toLocalDate().toString()
        );

        return CancellationPreviewDto.builder()
                .subscriptionId(sub.getId())
                .planName(planName)
                .currentPrice(sub.getCurrentPrice())
                .currency(sub.getCurrency())
                .cancellationTiming("END_OF_PERIOD")
                .effectiveDate(effectiveDate)
                .accessRetainedUntil(effectiveDate)
                .refundEligible(false)
                .canReverse(true)
                .autoRenewWillBeDisabled(true)
                .policySummary(policySummary)
                .cancellationReasons(List.of(
                        "Too expensive / Price increase",
                        "Missing features or integrations",
                        "Switched to an alternative solution",
                        "No longer looking for jobs / hiring complete",
                        "Temporary pause / Will resubscribe later",
                        "Other reason"
                ))
                .build();
    }

    @Override
    @Transactional
    public CancellationResponseDto requestCustomerCancellation(Long customerId, boolean isCompany, CancellationRequestDto request, String actor) {
        SubscriptionEntity sub = resolveActiveCustomerSubscription(customerId, isCompany);
        if (sub == null) {
            throw new ResourceNotFoundException("No active subscription found to cancel for customer: " + customerId);
        }

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<SubscriptionCancellationEntity> existing = cancellationRepository
                    .findBySubscriptionIdAndIdempotencyKey(sub.getId(), request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                SubscriptionCancellationEntity cancellation = existing.get();
                return CancellationResponseDto.builder()
                        .cancellationRef(cancellation.getCancellationRef())
                        .subscriptionId(sub.getId())
                        .status(sub.getStatus())
                        .cancellationType(cancellation.getCancellationType())
                        .scheduledEffectiveDate(cancellation.getScheduledEffectiveDate())
                        .immediate(cancellation.getCancellationType() == CancellationType.IMMEDIATE)
                        .accessEntitled(transitionPolicy.isEntitled(sub.getStatus()))
                        .message("Cancellation request already recorded.")
                        .build();
            }
        }
        return executeCancellation(sub, request.isImmediate(), request.getReason(), request.getFeedback(), actor, request.getIdempotencyKey());
    }

    @Override
    @Transactional
    public CancellationReversalResponseDto reverseCustomerCancellation(Long customerId, boolean isCompany, String actor) {
        SubscriptionEntity sub = resolveActiveCustomerSubscription(customerId, isCompany);
        if (sub == null) {
            throw new ResourceNotFoundException("No subscription found to reverse cancellation for customer: " + customerId);
        }

        return executeCancellationReversal(sub, actor);
    }

    @Override
    @Transactional
    public CancellationReversalResponseDto resumeCustomerSubscription(Long customerId, boolean isCompany, String actor) {
        SubscriptionEntity sub = resolveActiveCustomerSubscription(customerId, isCompany);
        if (sub == null) {
            throw new ResourceNotFoundException("No subscription found to resume for customer: " + customerId);
        }

        if (sub.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED) {
            return executeCancellationReversal(sub, actor);
        } else if (sub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD || sub.getStatus() == SubscriptionStatus.PAST_DUE) {
            throw new IllegalStateException("Subscription requires payment recovery. Please retry your payment method.");
        } else if (sub.getStatus() == SubscriptionStatus.ACTIVE) {
            return CancellationReversalResponseDto.builder()
                    .subscriptionId(sub.getId())
                    .status(sub.getStatus())
                    .autoRenew(sub.getAutoRenew())
                    .message("Subscription is already active.")
                    .build();
        } else {
            throw new IllegalStateException("Subscription in status " + sub.getStatus() + " cannot be directly resumed. Please select a new plan.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionLifecycleEventDto> getCustomerLifecycleHistory(Long customerId, boolean isCompany) {
        SubscriptionEntity sub = resolveActiveCustomerSubscription(customerId, isCompany);
        if (sub == null) {
            return Collections.emptyList();
        }
        return eventRepository.findBySubscriptionIdOrderByCreatedAtDesc(sub.getId())
                .stream()
                .map(SubscriptionLifecycleEventDto::fromEntity)
                .toList();
    }

    // =========================================================================
    // Super Admin Operations
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public LifecycleMetricsDto getMetrics() {
        long active = subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE);
        long cancelScheduled = subscriptionRepository.countByStatus(SubscriptionStatus.CANCEL_SCHEDULED);
        long inGrace = subscriptionRepository.countByStatus(SubscriptionStatus.IN_GRACE_PERIOD);
        long pastDue = subscriptionRepository.countByStatus(SubscriptionStatus.PAST_DUE);
        long expired = subscriptionRepository.countByStatus(SubscriptionStatus.EXPIRED);
        long canceled = subscriptionRepository.countByStatus(SubscriptionStatus.CANCELED);
        long totalCancellations = cancellationRepository.count();
        long revokedCancellations = cancellationRepository.countByStatus(CancellationStatus.REVOKED);

        return LifecycleMetricsDto.builder()
                .activeSubscriptions(active)
                .cancelScheduledSubscriptions(cancelScheduled)
                .inGracePeriodSubscriptions(inGrace)
                .pastDueSubscriptions(pastDue)
                .expiredSubscriptions(expired)
                .canceledSubscriptions(canceled)
                .totalCancellationsRecorded(totalCancellations)
                .revokedCancellationsCount(revokedCancellations)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SubscriptionLifecycleStatusDto> filterSubscriptions(String search, SubscriptionStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SubscriptionEntity> paged = subscriptionRepository.searchSubscriptions(
                status,
                (search != null && !search.isBlank()) ? search.trim() : null,
                pageable
        );

        return PageResponse.of(paged, s -> lifecycleService.getLifecycleStatus(s.getId()));
    }

    @Override
    @Transactional
    public CancellationResponseDto adminCancel(Long subscriptionId, CancellationRequestDto request, String actor) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        return executeCancellation(sub, request.isImmediate(), request.getReason(), request.getFeedback(), actor, null);
    }

    @Override
    @Transactional
    public CancellationReversalResponseDto adminReverseCancellation(Long subscriptionId, String actor) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        return executeCancellationReversal(sub, actor);
    }

    @Override
    @Transactional
    public SubscriptionEntity adminExtendGracePeriod(Long subscriptionId, ExtendGracePeriodRequestDto request, String actor) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime newGraceEnd;
        if (request.getNewGracePeriodEndDate() != null) {
            newGraceEnd = request.getNewGracePeriodEndDate();
        } else {
            int days = (request.getExtendDays() != null && request.getExtendDays() > 0) ? request.getExtendDays() : 7;
            LocalDateTime base = sub.getGracePeriodEndDate() != null && sub.getGracePeriodEndDate().isAfter(now)
                    ? sub.getGracePeriodEndDate() : now;
            newGraceEnd = base.plusDays(days);
        }

        SubscriptionStatus previousStatus = sub.getStatus();
        sub.setGracePeriodEndDate(newGraceEnd);
        if (sub.getStatus() == SubscriptionStatus.PAST_DUE) {
            sub.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);
            sub.setPaymentStatus("FAILED_RETRYING");
        }
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        recordLifecycleEvent(
                saved,
                LifecycleEventType.GRACE_PERIOD_EXTENDED,
                previousStatus,
                saved.getStatus(),
                newGraceEnd,
                request.getReason() != null ? request.getReason() : "Grace period extended by administrator",
                actor,
                "{\"newGracePeriodEndDate\":\"" + newGraceEnd + "\"}"
        );

        log.info("Administrator {} extended grace period for subscription {} until {}", actor, subscriptionId, newGraceEnd);
        return saved;
    }

    @Override
    @Transactional
    public SubscriptionEntity adminForceExpire(Long subscriptionId, String reason, String actor) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));

        SubscriptionStatus previousStatus = sub.getStatus();
        SubscriptionEntity expired = lifecycleService.expire(subscriptionId, reason != null ? reason : "Force expired by administrator", actor);

        recordLifecycleEvent(
                expired,
                LifecycleEventType.EXPIRATION_PROCESSED,
                previousStatus,
                SubscriptionStatus.EXPIRED,
                LocalDateTime.now(),
                reason,
                actor,
                "{\"forcedBy\":\"" + actor + "\"}"
        );

        return expired;
    }

    // =========================================================================
    // Background Sweep & Concurrency Management
    // =========================================================================

    @Override
    @Transactional
    public Map<String, Object> executeLifecycleSweep() {
        LocalDateTime now = LocalDateTime.now();
        log.info("Starting background subscription lifecycle sweep at {}", now);

        int cancellationsFinalized = processDueScheduledCancellations(now);
        int graceExpirations = processDueGracePeriodExpirations(now);
        int nonRenewingExpirations = processDueNonRenewingExpirations(now);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("executedAt", now);
        summary.put("cancellationsFinalized", cancellationsFinalized);
        summary.put("graceExpirations", graceExpirations);
        summary.put("nonRenewingExpirations", nonRenewingExpirations);
        summary.put("totalProcessed", cancellationsFinalized + graceExpirations + nonRenewingExpirations);

        log.info("Lifecycle sweep completed: {} cancellations finalized, {} grace expired, {} non-renewing expired",
                cancellationsFinalized, graceExpirations, nonRenewingExpirations);
        return summary;
    }

    @Override
    @Transactional
    public int processDueScheduledCancellations(LocalDateTime now) {
        List<SubscriptionEntity> due = subscriptionRepository.findDueScheduledCancellations(now);
        int count = 0;

        for (SubscriptionEntity sub : due) {
            try {
                log.info("Finalizing scheduled cancellation for subscription ID: {}", sub.getId());
                SubscriptionStatus previousStatus = sub.getStatus();
                transitionPolicy.assertTransitionPermitted(sub.getId(), previousStatus, SubscriptionStatus.CANCELED);

                sub.setStatus(SubscriptionStatus.CANCELED);
                sub.setCanceledAt(now);
                sub.setScheduledCancellationAt(null);
                sub.setCancellationEffectiveDate(now);
                sub.setAutoRenew(false);
                SubscriptionEntity saved = subscriptionRepository.save(sub);

                // Update cancellation entity record
                Optional<SubscriptionCancellationEntity> opt = cancellationRepository
                        .findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(sub.getId(), CancellationStatus.SCHEDULED);
                if (opt.isPresent()) {
                    SubscriptionCancellationEntity c = opt.get();
                    c.setStatus(CancellationStatus.COMPLETED);
                    c.setExecutedAt(now);
                    cancellationRepository.save(c);
                }

                recordLifecycleEvent(
                        saved,
                        LifecycleEventType.CANCELLATION_CONFIRMED,
                        previousStatus,
                        SubscriptionStatus.CANCELED,
                        now,
                        "Scheduled cancellation effective date reached",
                        "SYSTEM_LIFECYCLE_SCHEDULER",
                        null
                );

                if (entitlementProvisioningService != null) {
                    try {
                        entitlementProvisioningService.onSubscriptionCancelled(saved, true);
                    } catch (Exception ex) {
                        log.warn("Failed to revoke entitlements upon cancellation finalization for subId {}: {}", sub.getId(), ex.getMessage());
                    }
                }

                if (notificationService != null) {
                    try {
                        notificationService.sendCancellationCompletedNotification(saved, saved.getCancellationReason());
                    } catch (Exception ignored) {}
                }

                count++;
            } catch (Exception e) {
                log.error("Failed to finalize scheduled cancellation for subscription {}: {}", sub.getId(), e.getMessage());
            }
        }
        return count;
    }

    @Override
    @Transactional
    public int processDueGracePeriodExpirations(LocalDateTime now) {
        List<SubscriptionEntity> due = subscriptionRepository.findDueGracePeriodExpirations(now);
        int count = 0;

        for (SubscriptionEntity sub : due) {
            try {
                log.info("Expiring subscription past grace period ID: {}", sub.getId());
                SubscriptionStatus previousStatus = sub.getStatus();
                transitionPolicy.assertTransitionPermitted(sub.getId(), previousStatus, SubscriptionStatus.EXPIRED);

                sub.setStatus(SubscriptionStatus.EXPIRED);
                sub.setPaymentStatus("EXPIRED");
                sub.setAutoRenew(false);
                SubscriptionEntity saved = subscriptionRepository.save(sub);

                recordLifecycleEvent(
                        saved,
                        LifecycleEventType.GRACE_PERIOD_EXPIRED,
                        previousStatus,
                        SubscriptionStatus.EXPIRED,
                        now,
                        "Grace period expired without successful payment recovery",
                        "SYSTEM_LIFECYCLE_SCHEDULER",
                        null
                );

                if (entitlementProvisioningService != null) {
                    try {
                        entitlementProvisioningService.onSubscriptionExpired(saved);
                    } catch (Exception ex) {
                        log.warn("Failed to revoke entitlements upon grace period expiration for subId {}: {}", sub.getId(), ex.getMessage());
                    }
                }

                if (notificationService != null) {
                    try {
                        notificationService.sendSubscriptionExpiredNotification(saved);
                    } catch (Exception ignored) {}
                }

                count++;
            } catch (Exception e) {
                log.error("Failed to expire subscription past grace period {}: {}", sub.getId(), e.getMessage());
            }
        }
        return count;
    }

    @Override
    @Transactional
    public int processDueNonRenewingExpirations(LocalDateTime now) {
        List<SubscriptionEntity> due = subscriptionRepository.findDueNonRenewingExpirations(now);
        int count = 0;

        for (SubscriptionEntity sub : due) {
            try {
                log.info("Expiring non-renewing subscription ID: {}", sub.getId());
                SubscriptionStatus previousStatus = sub.getStatus();
                transitionPolicy.assertTransitionPermitted(sub.getId(), previousStatus, SubscriptionStatus.EXPIRED);

                sub.setStatus(SubscriptionStatus.EXPIRED);
                sub.setPaymentStatus("EXPIRED");
                sub.setAutoRenew(false);
                SubscriptionEntity saved = subscriptionRepository.save(sub);

                recordLifecycleEvent(
                        saved,
                        LifecycleEventType.EXPIRATION_PROCESSED,
                        previousStatus,
                        SubscriptionStatus.EXPIRED,
                        now,
                        "Subscription term completed with auto-renew disabled",
                        "SYSTEM_LIFECYCLE_SCHEDULER",
                        null
                );

                if (entitlementProvisioningService != null) {
                    try {
                        entitlementProvisioningService.onSubscriptionExpired(saved);
                    } catch (Exception ex) {
                        log.warn("Failed to revoke entitlements upon non-renewing expiration for subId {}: {}", sub.getId(), ex.getMessage());
                    }
                }

                if (notificationService != null) {
                    try {
                        notificationService.sendSubscriptionExpiredNotification(saved);
                    } catch (Exception ignored) {}
                }

                count++;
            } catch (Exception e) {
                log.error("Failed to expire non-renewing subscription {}: {}", sub.getId(), e.getMessage());
            }
        }
        return count;
    }

    // =========================================================================
    // Core Execution Helpers
    // =========================================================================

    private CancellationResponseDto executeCancellation(
            SubscriptionEntity sub, boolean immediate, String reason, String feedback, String actor, String idempotencyKey) {

        SubscriptionStatus previousStatus = sub.getStatus();
        SubscriptionStatus targetStatus = immediate ? SubscriptionStatus.CANCELED : SubscriptionStatus.CANCEL_SCHEDULED;
        transitionPolicy.assertTransitionPermitted(sub.getId(), previousStatus, targetStatus);

        LocalDateTime now = LocalDateTime.now();
        String safeReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Customer requested cancellation";
        String safeFeedback = (feedback != null && !feedback.isBlank()) ? feedback.trim() : null;
        String cancellationRef = "CAN-" + sub.getId() + "-" + System.currentTimeMillis();

        LocalDateTime effectiveDate;
        if (immediate) {
            effectiveDate = now;
            sub.setStatus(SubscriptionStatus.CANCELED);
            sub.setCanceledAt(now);
            sub.setScheduledCancellationAt(null);
            sub.setCancellationEffectiveDate(now);
            sub.setCancellationReason(safeReason);
            sub.setCancellationFeedback(safeFeedback);
            sub.setAutoRenew(false);

            // Record cancellation entry
            SubscriptionCancellationEntity cancellationRecord = SubscriptionCancellationEntity.builder()
                    .cancellationRef(cancellationRef)
                    .subscriptionId(sub.getId())
                    .billingAccountId(sub.getBillingAccountId() != null ? sub.getBillingAccountId() : 0L)
                    .customerId(resolveCustomerId(sub))
                    .cancellationType(CancellationType.IMMEDIATE)
                    .status(CancellationStatus.COMPLETED)
                    .requestedAt(now)
                    .scheduledEffectiveDate(effectiveDate)
                    .executedAt(now)
                    .reason(safeReason)
                    .feedback(safeFeedback)
                    .requestedBy(actor)
                    .idempotencyKey(idempotencyKey)
                    .build();
            cancellationRepository.save(cancellationRecord);

            // Cancel any open recovery case from Module 18
            cancelOpenRecoveryCaseIfExists(sub.getId());

            // Revoke entitlements immediately
            if (entitlementProvisioningService != null) {
                try {
                    entitlementProvisioningService.onSubscriptionCancelled(sub, true);
                } catch (Exception ex) {
                    log.warn("Entitlement update on immediate cancellation failed: {}", ex.getMessage());
                }
            }

            recordLifecycleEvent(
                    sub,
                    LifecycleEventType.IMMEDIATE_CANCELLATION,
                    previousStatus,
                    SubscriptionStatus.CANCELED,
                    effectiveDate,
                    safeReason,
                    actor,
                    "{\"immediate\":true}"
            );

            if (notificationService != null) {
                try {
                    notificationService.sendCancellationCompletedNotification(sub, safeReason);
                } catch (Exception ignored) {}
            }

        } else {
            // End of Period Cancellation
            effectiveDate = sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd()
                    : (sub.getNextBillingDate() != null ? sub.getNextBillingDate() : now.plusMonths(1));

            sub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            sub.setCanceledAt(now);
            sub.setScheduledCancellationAt(effectiveDate);
            sub.setCancellationEffectiveDate(effectiveDate);
            sub.setCancellationReason(safeReason);
            sub.setCancellationFeedback(safeFeedback);
            sub.setAutoRenew(false);

            SubscriptionCancellationEntity cancellationRecord = SubscriptionCancellationEntity.builder()
                    .cancellationRef(cancellationRef)
                    .subscriptionId(sub.getId())
                    .billingAccountId(sub.getBillingAccountId() != null ? sub.getBillingAccountId() : 0L)
                    .customerId(resolveCustomerId(sub))
                    .cancellationType(CancellationType.END_OF_PERIOD)
                    .status(CancellationStatus.SCHEDULED)
                    .requestedAt(now)
                    .scheduledEffectiveDate(effectiveDate)
                    .reason(safeReason)
                    .feedback(safeFeedback)
                    .requestedBy(actor)
                    .idempotencyKey(idempotencyKey)
                    .build();
            cancellationRepository.save(cancellationRecord);

            // Cancel open recovery case if applicable
            cancelOpenRecoveryCaseIfExists(sub.getId());

            // Entitlements preserved until effectiveDate
            if (entitlementProvisioningService != null) {
                try {
                    entitlementProvisioningService.onSubscriptionCancelled(sub, false);
                } catch (Exception ex) {
                    log.warn("Entitlement notification on scheduled cancellation failed: {}", ex.getMessage());
                }
            }

            recordLifecycleEvent(
                    sub,
                    LifecycleEventType.CANCELLATION_REQUESTED,
                    previousStatus,
                    SubscriptionStatus.CANCEL_SCHEDULED,
                    effectiveDate,
                    safeReason,
                    actor,
                    "{\"immediate\":false,\"effectiveDate\":\"" + effectiveDate + "\"}"
            );

            if (notificationService != null) {
                try {
                    notificationService.sendCancellationScheduledNotification(sub, safeReason);
                } catch (Exception ignored) {}
            }
        }

        SubscriptionEntity saved = subscriptionRepository.save(sub);
        boolean accessEntitled = transitionPolicy.isEntitled(saved.getStatus());

        return CancellationResponseDto.builder()
                .cancellationRef(cancellationRef)
                .subscriptionId(saved.getId())
                .status(saved.getStatus())
                .cancellationType(immediate ? CancellationType.IMMEDIATE : CancellationType.END_OF_PERIOD)
                .scheduledEffectiveDate(effectiveDate)
                .immediate(immediate)
                .accessEntitled(accessEntitled)
                .message(immediate
                        ? "Subscription canceled immediately. Access has ended."
                        : "Cancellation scheduled for " + effectiveDate.toLocalDate() + ". You retain access until this date.")
                .build();
    }

    private CancellationReversalResponseDto executeCancellationReversal(SubscriptionEntity sub, String actor) {
        SubscriptionStatus previousStatus = sub.getStatus();
        transitionPolicy.assertTransitionPermitted(sub.getId(), previousStatus, SubscriptionStatus.ACTIVE);

        if (sub.getStatus() != SubscriptionStatus.CANCEL_SCHEDULED) {
            throw new IllegalStateException("Cannot reverse cancellation: subscription is in state " + sub.getStatus() + ", expected CANCEL_SCHEDULED.");
        }

        LocalDateTime now = LocalDateTime.now();

        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setAutoRenew(true);
        sub.setCanceledAt(null);
        sub.setScheduledCancellationAt(null);
        sub.setCancellationEffectiveDate(null);
        sub.setCancellationReason(null);
        sub.setCancellationFeedback(null);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        // Mark cancellation record REVOKED
        Optional<SubscriptionCancellationEntity> opt = cancellationRepository
                .findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(sub.getId(), CancellationStatus.SCHEDULED);
        if (opt.isPresent()) {
            SubscriptionCancellationEntity c = opt.get();
            c.setStatus(CancellationStatus.REVOKED);
            c.setRevokedAt(now);
            c.setRevokedBy(actor);
            cancellationRepository.save(c);
        }

        recordLifecycleEvent(
                saved,
                LifecycleEventType.CANCELLATION_REVOKED,
                previousStatus,
                SubscriptionStatus.ACTIVE,
                now,
                "Customer or administrator reversed scheduled cancellation",
                actor,
                null
        );

        // Restore / verify active entitlements
        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionActivated(saved, "CANCELLATION_REVOKED");
            } catch (Exception ex) {
                log.warn("Failed to verify entitlements on cancellation reversal: {}", ex.getMessage());
            }
        }

        log.info("Cancellation reversed for subscription {}. Resumed as ACTIVE with auto-renew.", saved.getId());
        return CancellationReversalResponseDto.builder()
                .subscriptionId(saved.getId())
                .status(saved.getStatus())
                .autoRenew(saved.getAutoRenew())
                .message("Scheduled cancellation reversed successfully. Your subscription remains active and auto-renewal is restored.")
                .build();
    }

    private void cancelOpenRecoveryCaseIfExists(Long subscriptionId) {
        if (recoveryCaseRepository == null) return;
        try {
            Optional<PaymentRecoveryCaseEntity> caseOpt = recoveryCaseRepository
                    .findTopBySubscriptionIdAndStatusInOrderByCreatedAtDesc(
                            subscriptionId,
                            List.of(RecoveryStatus.OPEN, RecoveryStatus.RETRY_SCHEDULED, RecoveryStatus.PROCESSING,
                                    RecoveryStatus.ACTION_REQUIRED, RecoveryStatus.OUTCOME_PENDING, RecoveryStatus.GRACE_PERIOD)
                    );
            if (caseOpt.isPresent()) {
                PaymentRecoveryCaseEntity rc = caseOpt.get();
                rc.setStatus(RecoveryStatus.CANCELLED);
                rc.setLockedUntil(null);
                rc.setReconciliationNotes("Subscription canceled during active recovery.");
                recoveryCaseRepository.save(rc);
                log.info("Active payment recovery case {} canceled due to subscription cancellation.", rc.getRecoveryCaseRef());
            }
        } catch (Exception ex) {
            log.warn("Failed to cancel open recovery case for subId {}: {}", subscriptionId, ex.getMessage());
        }
    }

    private void recordLifecycleEvent(
            SubscriptionEntity sub,
            LifecycleEventType eventType,
            SubscriptionStatus fromStatus,
            SubscriptionStatus toStatus,
            LocalDateTime effectiveDate,
            String reason,
            String actor,
            String metadataJson) {

        try {
            SubscriptionLifecycleEventEntity event = SubscriptionLifecycleEventEntity.builder()
                    .subscriptionId(sub.getId())
                    .billingAccountId(sub.getBillingAccountId() != null ? sub.getBillingAccountId() : 0L)
                    .eventType(eventType)
                    .fromStatus(fromStatus)
                    .toStatus(toStatus)
                    .effectiveDate(effectiveDate)
                    .reason(reason)
                    .actor(actor != null ? actor : "SYSTEM")
                    .metadataJson(metadataJson)
                    .build();
            eventRepository.save(event);

            if (billingOutboxService != null) {
                if (eventType == LifecycleEventType.SUBSCRIPTION_ACTIVATED) {
                    billingOutboxService.publishSubscriptionActivated(sub, actor);
                } else if (eventType == LifecycleEventType.SUBSCRIPTION_RENEWED) {
                    billingOutboxService.publishSubscriptionRenewed(sub, null, actor);
                } else if (eventType == LifecycleEventType.CANCELLATION_REQUESTED
                        || eventType == LifecycleEventType.CANCELLATION_CONFIRMED
                        || eventType == LifecycleEventType.IMMEDIATE_CANCELLATION) {
                    billingOutboxService.publishSubscriptionCancelled(sub, reason, actor);
                } else if (eventType == LifecycleEventType.EXPIRATION_PROCESSED
                        || eventType == LifecycleEventType.GRACE_PERIOD_EXPIRED) {
                    billingOutboxService.publishSubscriptionExpired(sub, reason, actor);
                }
            }

            if (billingAuditTrailService != null) {
                String diffJson = String.format("{\"fromStatus\":\"%s\",\"toStatus\":\"%s\",\"effectiveDate\":\"%s\"}",
                        fromStatus, toStatus, effectiveDate);
                billingAuditTrailService.recordSubscriptionEvent(
                        "SUBSCRIPTION_" + eventType.name(),
                        String.valueOf(sub.getId()),
                        sub.getBillingAccountId() != null ? sub.getBillingAccountId() : 0L,
                        "Subscription " + eventType.name() + " processed: " + (reason != null ? reason : ""),
                        diffJson,
                        "CORR-" + sub.getId() + "-" + System.currentTimeMillis()
                );
            }
        } catch (Exception ex) {
            log.warn("Failed to persist lifecycle event: {}", ex.getMessage());
        }
    }

    private SubscriptionEntity resolveActiveCustomerSubscription(Long customerId, boolean isCompany) {
        List<SubscriptionEntity> subs = isCompany
                ? subscriptionRepository.findByCompanyId(customerId)
                : subscriptionRepository.findByUserId(customerId);

        if (subs == null || subs.isEmpty()) {
            return null;
        }

        // Return first subscription that is ACTIVE, CANCEL_SCHEDULED, or IN_GRACE_PERIOD
        return subs.stream()
                .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE ||
                             s.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED ||
                             s.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD ||
                             s.getStatus() == SubscriptionStatus.PAST_DUE)
                .findFirst()
                .orElse(subs.get(subs.size() - 1));
    }

    private Long resolveCustomerId(SubscriptionEntity sub) {
        if (sub.getCompanyId() != null) return sub.getCompanyId();
        if (sub.getUserId() != null) return sub.getUserId();
        return 0L;
    }
}
