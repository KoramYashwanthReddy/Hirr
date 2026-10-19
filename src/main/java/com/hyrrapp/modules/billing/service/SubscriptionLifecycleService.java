package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.domain.model.BillingPeriod;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.SubscriptionAggregate;
import com.hyrrapp.modules.billing.domain.service.SubscriptionDomainService;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.SubscriptionLifecycleStatusDto;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative Application Service executing subscription state machine transitions,
 * enforcing transition policies, maintaining lifecycle timestamps, publishing domain events,
 * and recording non-repudiable audit trails.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionLifecycleService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionTransitionPolicy transitionPolicy;
    private final SubscriptionDomainService domainService;
    private final BillingSecurityAuditService auditService;
    private final BillingNotificationService notificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;

    public void setEntitlementProvisioningService(com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService) {
        this.entitlementProvisioningService = entitlementProvisioningService;
    }

    /**
     * Retrieves the authoritative lifecycle status and transition options for a subscription.
     */
    @Transactional(readOnly = true)
    public SubscriptionLifecycleStatusDto getLifecycleStatus(Long subId) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus current = sub.getStatus();

        return SubscriptionLifecycleStatusDto.builder()
                .subscriptionId(sub.getId())
                .status(current)
                .statusDescription(transitionPolicy.getStatusDescription(current))
                .entitled(transitionPolicy.isEntitled(current))
                .billable(transitionPolicy.canBeBilled(current))
                .terminal(transitionPolicy.isTerminal(current))
                .permittedNextStates(transitionPolicy.getPermittedNextStates(current))
                .startDate(sub.getStartDate())
                .renewalDate(sub.getRenewalDate())
                .nextBillingDate(sub.getNextBillingDate())
                .trialExpirationDate(sub.getTrialExpirationDate())
                .canceledAt(sub.getCanceledAt())
                .cancellationReason(sub.getCancellationReason())
                .gracePeriodEndDate(sub.getGracePeriodEndDate())
                .retryCount(sub.getRetryCount())
                .autoRenew(sub.getAutoRenew())
                .paymentStatus(sub.getPaymentStatus())
                .lastUpdatedAt(sub.getUpdatedAt())
                .build();
    }

    /**
     * Authoritatively activates a subscription (e.g. upon payment confirmation, trial conversion, or lifting suspension).
     */
    @Transactional
    public SubscriptionEntity activate(Long subId, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();
        if (previousStatus == SubscriptionStatus.ACTIVE) {
            log.info("Subscription {} is already ACTIVE. Idempotent activate returning existing entity without repeating side effects.", subId);
            return sub;
        }
        SubscriptionStatus targetStatus = SubscriptionStatus.ACTIVE;

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        SubscriptionAggregate aggregate = toAggregate(sub);
        LocalDateTime now = LocalDateTime.now();
        aggregate.activate(now);

        domainService.applyToEntity(aggregate, sub);
        sub.setPaymentStatus("PAID");
        sub.setGracePeriodEndDate(null);
        sub.setRetryCount(0);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionActivated(saved, "LIFECYCLE_ACTIVATE");
            } catch (Exception ex) {
                log.warn("Failed to provision entitlements on subscription activation: {}", ex.getMessage());
            }
        }

        domainService.publishEvents(aggregate);

        try {
            notificationService.sendSubscriptionActivatedNotification(saved);
        } catch (Exception ex) {
            log.warn("Failed to dispatch subscription activated notification: {}", ex.getMessage());
        }

        recordAudit(saved, actorEmail, "ACTIVATE_SUBSCRIPTION", previousStatus, targetStatus, "Subscription activated successfully", null);
        return saved;
    }

    /**
     * Authoritatively cancels a subscription immediately or schedules cancellation for period end.
     */
    @Transactional
    public SubscriptionEntity cancel(Long subId, String reason, boolean immediate, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();
        SubscriptionStatus targetStatus = immediate ? SubscriptionStatus.CANCELED : SubscriptionStatus.CANCEL_SCHEDULED;
        if (previousStatus == targetStatus) {
            log.info("Subscription {} is already in target cancellation status {}. Idempotent cancel returning existing entity.", subId, targetStatus);
            return sub;
        }

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        SubscriptionAggregate aggregate = toAggregate(sub);
        LocalDateTime now = LocalDateTime.now();
        aggregate.cancel(reason, immediate, now);

        domainService.applyToEntity(aggregate, sub);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionCancelled(saved, immediate);
            } catch (Exception ex) {
                log.warn("Failed to update entitlements on subscription cancellation: {}", ex.getMessage());
            }
        }

        domainService.publishEvents(aggregate);

        try {
            if (immediate) {
                notificationService.sendCancellationCompletedNotification(saved, reason);
            } else {
                notificationService.sendCancellationScheduledNotification(saved, reason);
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch cancellation notification: {}", ex.getMessage());
        }

        String action = immediate ? "IMMEDIATE_CANCEL_SUBSCRIPTION" : "SCHEDULE_CANCEL_SUBSCRIPTION";
        recordAudit(saved, actorEmail, action, previousStatus, targetStatus,
                "Subscription " + (immediate ? "canceled immediately" : "scheduled for cancellation at period end") + ". Reason: " + reason, reason);
        return saved;
    }

    /**
     * Revokes a scheduled cancellation, restoring the subscription to normal ACTIVE status with auto-renew.
     */
    @Transactional
    public SubscriptionEntity revokeCancellation(Long subId, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();
        if (previousStatus == SubscriptionStatus.ACTIVE && sub.getCanceledAt() == null) {
            log.info("Subscription {} is already ACTIVE with no scheduled cancellation. Idempotent revoke returning existing entity.", subId);
            return sub;
        }
        SubscriptionStatus targetStatus = SubscriptionStatus.ACTIVE;

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setAutoRenew(true);
        sub.setCanceledAt(null);
        sub.setCancellationReason(null);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        recordAudit(saved, actorEmail, "REVOKE_SCHEDULED_CANCELLATION", previousStatus, targetStatus,
                "Scheduled cancellation revoked; subscription resumed as ACTIVE", null);
        return saved;
    }

    /**
     * Renews an active subscription for the subsequent billing cycle.
     */
    @Transactional
    public SubscriptionEntity renew(Long subId, LocalDateTime nextPeriodEnd, BigDecimal renewedPrice, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();
        SubscriptionStatus targetStatus = SubscriptionStatus.ACTIVE;

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        LocalDateTime cycleStart = sub.getNextBillingDate() != null ? sub.getNextBillingDate() : LocalDateTime.now();
        LocalDateTime cycleEnd = nextPeriodEnd != null ? nextPeriodEnd : cycleStart.plusMonths(1);

        BillingPeriod nextPeriod = BillingPeriod.of(cycleStart, cycleEnd);
        Money price = renewedPrice != null ? Money.of(renewedPrice, sub.getCurrency()) : null;

        SubscriptionAggregate aggregate = toAggregate(sub);
        aggregate.renew(nextPeriod, price);

        domainService.applyToEntity(aggregate, sub);
        sub.setRenewalDate(cycleStart);
        sub.setNextBillingDate(cycleEnd);
        sub.setPaymentStatus("PAID");
        sub.setGracePeriodEndDate(null);
        sub.setRetryCount(0);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionRenewed(saved, cycleEnd, "LIFECYCLE_RENEWAL");
            } catch (Exception ex) {
                log.warn("Failed to update entitlements on subscription renewal: {}", ex.getMessage());
            }
        }

        domainService.publishEvents(aggregate);

        recordAudit(saved, actorEmail, "RENEW_SUBSCRIPTION", previousStatus, targetStatus,
                "Subscription renewed successfully until " + cycleEnd.toLocalDate(), null);
        return saved;
    }

    /**
     * Authoritatively handles recurring payment failure, transitioning to IN_GRACE_PERIOD or PAST_DUE.
     */
    @Transactional
    public SubscriptionEntity handlePaymentFailure(Long subId, String failureReason, int graceDays, int maxRetries, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();

        LocalDateTime now = LocalDateTime.now();
        int currentRetries = (sub.getRetryCount() != null ? sub.getRetryCount() : 0) + 1;
        sub.setRetryCount(currentRetries);

        if (sub.getGracePeriodEndDate() == null) {
            sub.setGracePeriodEndDate(now.plusDays(graceDays > 0 ? graceDays : 7));
        }

        boolean withinGrace = now.isBefore(sub.getGracePeriodEndDate()) && currentRetries < maxRetries;
        SubscriptionStatus targetStatus = withinGrace ? SubscriptionStatus.IN_GRACE_PERIOD : SubscriptionStatus.PAST_DUE;

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        sub.setStatus(targetStatus);
        sub.setPaymentStatus(withinGrace ? "FAILED_RETRYING" : "UNPAID");
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        try {
            notificationService.sendRenewalFailedNotification(saved, failureReason);
            if (targetStatus == SubscriptionStatus.IN_GRACE_PERIOD) {
                notificationService.sendGracePeriodStartedNotification(saved,
                        saved.getGracePeriodEndDate() != null ? saved.getGracePeriodEndDate().toLocalDate().toString() : "7 days");
            } else if (targetStatus == SubscriptionStatus.PAST_DUE) {
                notificationService.sendSubscriptionExpiredNotification(saved);
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch payment failure notifications: {}", ex.getMessage());
        }

        recordAudit(saved, actorEmail, "PAYMENT_FAILURE_TRANSITION", previousStatus, targetStatus,
                "Payment attempt #" + currentRetries + " failed. Transitioned to " + targetStatus + ". Reason: " + failureReason, failureReason);
        return saved;
    }

    /**
     * Authoritatively expires a subscription after billing term, trial conclusion, or cancellation period elapses.
     */
    @Transactional
    public SubscriptionEntity expire(Long subId, String reason, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();
        SubscriptionStatus targetStatus = SubscriptionStatus.EXPIRED;

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        SubscriptionAggregate aggregate = toAggregate(sub);
        aggregate.expire(LocalDateTime.now());

        domainService.applyToEntity(aggregate, sub);
        sub.setAutoRenew(false);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        if (entitlementProvisioningService != null) {
            try {
                entitlementProvisioningService.onSubscriptionExpired(saved);
            } catch (Exception ex) {
                log.warn("Failed to update entitlements on subscription expiration: {}", ex.getMessage());
            }
        }

        try {
            notificationService.sendSubscriptionExpiredNotification(saved);
        } catch (Exception ex) {
            log.warn("Failed to dispatch expiration notification: {}", ex.getMessage());
        }

        recordAudit(saved, actorEmail, "EXPIRE_SUBSCRIPTION", previousStatus, targetStatus,
                "Subscription expired. Reason: " + reason, reason);
        return saved;
    }

    /**
     * Administratively suspends a subscription (e.g. for security review or chargeback disputes).
     */
    @Transactional
    public SubscriptionEntity suspend(Long subId, String reason, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();
        SubscriptionStatus targetStatus = SubscriptionStatus.SUSPENDED;

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        sub.setStatus(SubscriptionStatus.SUSPENDED);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        recordAudit(saved, actorEmail, "SUSPEND_SUBSCRIPTION", previousStatus, targetStatus,
                "Subscription suspended administratively. Reason: " + reason, reason);
        return saved;
    }

    /**
     * Lifts administrative suspension, restoring active standing.
     */
    @Transactional
    public SubscriptionEntity unsuspend(Long subId, String actorEmail) {
        SubscriptionEntity sub = getSubscriptionOrThrow(subId);
        SubscriptionStatus previousStatus = sub.getStatus();
        SubscriptionStatus targetStatus = SubscriptionStatus.ACTIVE;

        transitionPolicy.assertTransitionPermitted(subId, previousStatus, targetStatus);

        sub.setStatus(SubscriptionStatus.ACTIVE);
        SubscriptionEntity saved = subscriptionRepository.save(sub);

        recordAudit(saved, actorEmail, "UNSUSPEND_SUBSCRIPTION", previousStatus, targetStatus,
                "Subscription suspension lifted; status restored to ACTIVE", null);
        return saved;
    }

    private SubscriptionEntity getSubscriptionOrThrow(Long subId) {
        return subscriptionRepository.findById(subId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subId));
    }

    private SubscriptionAggregate toAggregate(SubscriptionEntity entity) {
        String planCode = planRepository.findById(entity.getPlanId())
                .map(SubscriptionPlanEntity::getCode)
                .orElse("UNKNOWN");
        return domainService.toAggregate(entity, planCode);
    }

    private void recordAudit(SubscriptionEntity sub, String actorEmail, String action,
                             SubscriptionStatus from, SubscriptionStatus to, String summary, String reason) {
        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SYSTEM_LIFECYCLE_ENGINE";
        String metadata = String.format("{\"previousStatus\":\"%s\",\"targetStatus\":\"%s\",\"subscriptionId\":%d}",
                from, to, sub.getId());
        try {
            auditService.recordAuditEvent(
                    actor,
                    "SUPER_ADMIN",
                    action,
                    "Subscription",
                    sub.getId().toString(),
                    "SUCCESS",
                    "INFO",
                    summary,
                    reason,
                    "127.0.0.1",
                    "lifecycle-" + System.currentTimeMillis(),
                    metadata
            );
        } catch (Exception ex) {
            log.warn("Failed to record lifecycle audit log: {}", ex.getMessage());
        }
    }
}
