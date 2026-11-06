package com.hyrrapp.modules.billing.reconciliation;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.enforcement.service.RecruitmentEntitlementEnforcementService;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.reconciliation.dto.ReconciliationRunSummaryDto;
import com.hyrrapp.modules.billing.reconciliation.dto.SubscriptionReconciliationResultDto;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookEventProcessingService;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionReconciliationServiceImpl implements SubscriptionReconciliationService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionReconciliationAuditRepository auditRepository;
    private final BillingWebhookEventRepository webhookEventRepository;
    private final WebhookEventProcessingService webhookProcessingService;

    @Autowired(required = false)
    private TransactionalOutboxService transactionalOutboxService;

    @Autowired(required = false)
    private RecruitmentEntitlementEvaluationService entitlementEvaluationService;

    @Autowired(required = false)
    private RecruitmentEntitlementEnforcementService enforcementService;

    @Override
    @Transactional
    public SubscriptionReconciliationResultDto reconcileCompanySubscription(Long companyId, boolean dryRun, String actor, String correlationId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID must not be null");
        }
        String corrId = correlationId != null ? correlationId : UUID.randomUUID().toString();
        String operator = actor != null ? actor : "SYSTEM";

        List<SubscriptionEntity> subs = subscriptionRepository.findByCompanyId(companyId);
        if (subs.isEmpty()) {
            return SubscriptionReconciliationResultDto.builder()
                    .companyId(companyId)
                    .discrepancyFound(false)
                    .actionTaken("NO_SUBSCRIPTION_FOUND")
                    .reconciledAt(LocalDateTime.now())
                    .correlationId(corrId)
                    .message("No subscription records found for company")
                    .build();
        }

        // Target the active or latest subscription
        SubscriptionEntity subscription = subs.stream()
                .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE || s.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED
                        || s.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD || s.getStatus() == SubscriptionStatus.PAST_DUE)
                .findFirst()
                .orElse(subs.get(0));

        SubscriptionStatus statusBefore = subscription.getStatus();
        LocalDateTime now = LocalDateTime.now();
        boolean discrepancyFound = false;
        String discrepancyType = "NONE";
        String actionTaken = "NO_ACTION";
        String details = "";

        // 1. Check expired subscriptions (Period ended and non-renewing)
        if ((subscription.getStatus() == SubscriptionStatus.ACTIVE || subscription.getStatus() == SubscriptionStatus.TRIALING)
                && subscription.getCurrentPeriodEnd() != null
                && subscription.getCurrentPeriodEnd().isBefore(now)) {

            discrepancyFound = true;
            if (Boolean.FALSE.equals(subscription.getAutoRenew())) {
                discrepancyType = "PERIOD_END_DESYNC";
                actionTaken = "EXPIRED";
                details = "Subscription period ended at " + subscription.getCurrentPeriodEnd() + " with autoRenew=false. Reconciled to EXPIRED.";
                if (!dryRun) {
                    subscription.setStatus(SubscriptionStatus.EXPIRED);
                    publishOutboxEvent(EventType.SUBSCRIPTION_EXPIRED, subscription, corrId);
                }
            } else {
                discrepancyType = "RENEWAL_OVERDUE";
                actionTaken = "TRANSITION_TO_GRACE_PERIOD";
                details = "Subscription period ended without verified renewal. Reconciled to IN_GRACE_PERIOD.";
                if (!dryRun) {
                    subscription.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);
                    if (subscription.getGracePeriodEndDate() == null) {
                        subscription.setGracePeriodEndDate(now.plusDays(7));
                    }
                }
            }
        }
        // 2. Check scheduled cancellation boundary reached
        else if (subscription.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED
                && subscription.getCurrentPeriodEnd() != null
                && subscription.getCurrentPeriodEnd().isBefore(now)) {

            discrepancyFound = true;
            discrepancyType = "SCHEDULED_CANCELLATION_DUE";
            actionTaken = "FINALIZED_CANCELLATION";
            details = "Scheduled cancellation date reached. Reconciled to CANCELED.";
            if (!dryRun) {
                subscription.setStatus(SubscriptionStatus.CANCELED);
                publishOutboxEvent(EventType.SUBSCRIPTION_CANCELLED, subscription, corrId);
            }
        }
        // 3. Check pending plan change boundary reached
        else if (subscription.getPendingPlanId() != null
                && subscription.getPendingPlanEffectiveDate() != null
                && subscription.getPendingPlanEffectiveDate().isBefore(now)) {

            discrepancyFound = true;
            discrepancyType = "PLAN_CHANGE_BOUNDARY_REACHED";
            actionTaken = "APPLIED_PENDING_PLAN";
            details = "Applying pending plan change to planId " + subscription.getPendingPlanId();
            if (!dryRun) {
                subscription.setPlanId(subscription.getPendingPlanId());
                if (subscription.getPendingPlanVersionId() != null) {
                    subscription.setPlanVersionId(subscription.getPendingPlanVersionId());
                }
                subscription.setPendingPlanId(null);
                subscription.setPendingPlanVersionId(null);
                subscription.setPendingPlanEffectiveDate(null);
                publishOutboxEvent(EventType.SUBSCRIPTION_PLAN_CHANGED, subscription, corrId);
            }
        }

        if (!dryRun && discrepancyFound) {
            subscriptionRepository.save(subscription);
            invalidateModule28Caches(companyId);

            SubscriptionReconciliationAuditEntity audit = SubscriptionReconciliationAuditEntity.builder()
                    .companyId(companyId)
                    .subscriptionId(subscription.getId())
                    .previousStatus(statusBefore)
                    .reconciledStatus(subscription.getStatus())
                    .discrepancyType(discrepancyType)
                    .actionTaken(actionTaken)
                    .discrepancyDetails(details)
                    .actor(operator)
                    .correlationId(corrId)
                    .reconciledAt(now)
                    .build();
            auditRepository.save(audit);
        }

        return SubscriptionReconciliationResultDto.builder()
                .companyId(companyId)
                .subscriptionId(subscription.getId())
                .statusBefore(statusBefore.name())
                .statusAfter(subscription.getStatus().name())
                .providerStatus("SYNCHRONIZED")
                .discrepancyFound(discrepancyFound)
                .discrepancyType(discrepancyType)
                .actionTaken(actionTaken)
                .reconciledAt(now)
                .correlationId(corrId)
                .message(discrepancyFound ? "Reconciliation applied: " + details : "Subscription is in sync with billing invariants")
                .build();
    }

    @Override
    @Transactional
    public ReconciliationRunSummaryDto reconcileAllSubscriptions(boolean dryRun, String actor, String correlationId) {
        String runId = "RUN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String corrId = correlationId != null ? correlationId : UUID.randomUUID().toString();
        LocalDateTime startTime = LocalDateTime.now();

        List<SubscriptionEntity> eligibleSubs = subscriptionRepository.findByStatusIn(List.of(
                SubscriptionStatus.ACTIVE,
                SubscriptionStatus.CANCEL_SCHEDULED,
                SubscriptionStatus.IN_GRACE_PERIOD,
                SubscriptionStatus.PAST_DUE
        ));

        int scanned = 0;
        int found = 0;
        int resolved = 0;

        for (SubscriptionEntity sub : eligibleSubs) {
            scanned++;
            if (sub.getCompanyId() != null) {
                SubscriptionReconciliationResultDto res = reconcileCompanySubscription(sub.getCompanyId(), dryRun, actor, corrId);
                if (res.isDiscrepancyFound()) {
                    found++;
                    if (!dryRun) {
                        resolved++;
                    }
                }
            }
        }

        return ReconciliationRunSummaryDto.builder()
                .runId(runId)
                .totalSubscriptionsScanned(scanned)
                .discrepanciesFound(found)
                .discrepanciesResolved(resolved)
                .manualReviewRequired(0)
                .startedAt(startTime)
                .completedAt(LocalDateTime.now())
                .dryRun(dryRun)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionReconciliationAuditEntity> getCompanyReconciliationHistory(Long companyId) {
        return auditRepository.findByCompanyIdOrderByReconciledAtDesc(companyId);
    }

    @Override
    @Transactional
    public void processSubscriptionRenewal(Long subscriptionId, String providerPaymentId, LocalDateTime newPeriodEnd, String correlationId) {
        SubscriptionEntity subscription = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        SubscriptionStatus prevStatus = subscription.getStatus();
        LocalDateTime now = LocalDateTime.now();

        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setRetryCount(0);
        subscription.setLastSuccessfulRenewalDate(now);
        subscription.setCurrentPeriodStart(subscription.getCurrentPeriodEnd() != null ? subscription.getCurrentPeriodEnd() : now);
        subscription.setCurrentPeriodEnd(newPeriodEnd != null ? newPeriodEnd : now.plusMonths(1));
        subscription.setRenewalDate(subscription.getCurrentPeriodEnd());
        subscription.setNextBillingDate(subscription.getCurrentPeriodEnd());
        subscription.setGracePeriodEndDate(null);

        subscriptionRepository.save(subscription);
        invalidateModule28Caches(subscription.getCompanyId());

        publishOutboxEvent(EventType.SUBSCRIPTION_RENEWED, subscription, correlationId);

        recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, SubscriptionStatus.ACTIVE,
                "SUBSCRIPTION_RENEWED", "RENEWAL_CONFIRMED", "Provider payment " + providerPaymentId, correlationId);
    }

    @Override
    @Transactional
    public void processSubscriptionUpgrade(Long subscriptionId, Long newPlanId, Long newPlanVersionId, boolean immediate, String actor, String correlationId) {
        SubscriptionEntity subscription = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        SubscriptionPlanEntity newPlan = planRepository.findById(newPlanId)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + newPlanId));

        SubscriptionStatus prevStatus = subscription.getStatus();

        if (immediate) {
            subscription.setPlanId(newPlanId);
            subscription.setPlanVersionId(newPlanVersionId != null ? newPlanVersionId : 1L);
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            subscription.setPendingPlanId(null);
            subscription.setPendingPlanVersionId(null);
            subscription.setPendingPlanEffectiveDate(null);

            subscriptionRepository.save(subscription);
            invalidateModule28Caches(subscription.getCompanyId());

            publishOutboxEvent(EventType.SUBSCRIPTION_PLAN_CHANGED, subscription, correlationId);

            recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, SubscriptionStatus.ACTIVE,
                    "IMMEDIATE_UPGRADE", "UPGRADE_ACTIVATED", "Upgraded to plan " + newPlan.getCode(), correlationId);
        } else {
            subscription.setPendingPlanId(newPlanId);
            subscription.setPendingPlanVersionId(newPlanVersionId != null ? newPlanVersionId : 1L);
            subscription.setPendingPlanEffectiveDate(subscription.getCurrentPeriodEnd());

            subscriptionRepository.save(subscription);

            recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, subscription.getStatus(),
                    "SCHEDULED_UPGRADE", "UPGRADE_SCHEDULED", "Scheduled upgrade to plan " + newPlan.getCode() + " at " + subscription.getCurrentPeriodEnd(), correlationId);
        }
    }

    @Override
    @Transactional
    public void processSubscriptionDowngrade(Long subscriptionId, Long newPlanId, Integer newVersion, boolean endOfPeriod, String actor, String correlationId) {
        SubscriptionEntity subscription = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        SubscriptionPlanEntity newPlan = planRepository.findById(newPlanId)
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + newPlanId));

        SubscriptionStatus prevStatus = subscription.getStatus();

        if (endOfPeriod) {
            subscription.setPendingPlanId(newPlanId);
            subscription.setPendingPlanVersionId(newVersion != null ? newVersion.longValue() : 1L);
            subscription.setPendingPlanEffectiveDate(subscription.getCurrentPeriodEnd());

            subscriptionRepository.save(subscription);

            recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, subscription.getStatus(),
                    "SCHEDULED_DOWNGRADE", "DOWNGRADE_SCHEDULED", "Scheduled downgrade to plan " + newPlan.getCode() + " at " + subscription.getCurrentPeriodEnd(), correlationId);
        } else {
            subscription.setPlanId(newPlanId);
            subscription.setPlanVersionId(newVersion != null ? newVersion.longValue() : 1L);
            subscription.setPendingPlanId(null);
            subscription.setPendingPlanVersionId(null);
            subscription.setPendingPlanEffectiveDate(null);

            subscriptionRepository.save(subscription);
            invalidateModule28Caches(subscription.getCompanyId());

            publishOutboxEvent(EventType.SUBSCRIPTION_PLAN_CHANGED, subscription, correlationId);

            recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, subscription.getStatus(),
                    "IMMEDIATE_DOWNGRADE", "DOWNGRADE_ACTIVATED", "Immediate downgrade to plan " + newPlan.getCode(), correlationId);
        }
    }

    @Override
    @Transactional
    public void processSubscriptionCancellation(Long subscriptionId, boolean immediate, String reason, String actor, String correlationId) {
        SubscriptionEntity subscription = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        SubscriptionStatus prevStatus = subscription.getStatus();
        LocalDateTime now = LocalDateTime.now();

        if (immediate) {
            subscription.setStatus(SubscriptionStatus.CANCELED);
            subscription.setCanceledAt(now);
            subscription.setCancellationReason(reason);
            subscription.setAutoRenew(false);

            subscriptionRepository.save(subscription);
            invalidateModule28Caches(subscription.getCompanyId());

            publishOutboxEvent(EventType.SUBSCRIPTION_CANCELLED, subscription, correlationId);

            recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, SubscriptionStatus.CANCELED,
                    "IMMEDIATE_CANCELLATION", "CANCELLED", reason, correlationId);
        } else {
            subscription.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            subscription.setScheduledCancellationAt(now);
            subscription.setCancellationEffectiveDate(subscription.getCurrentPeriodEnd());
            subscription.setCancellationReason(reason);
            subscription.setAutoRenew(false);

            subscriptionRepository.save(subscription);

            publishOutboxEvent(EventType.SUBSCRIPTION_CANCELLED, subscription, correlationId);

            recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, SubscriptionStatus.CANCEL_SCHEDULED,
                    "SCHEDULED_CANCELLATION", "CANCEL_SCHEDULED", "Access retained until " + subscription.getCurrentPeriodEnd(), correlationId);
        }
    }

    @Override
    @Transactional
    public void processSubscriptionExpiry(Long subscriptionId, String reason, String actor, String correlationId) {
        SubscriptionEntity subscription = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));

        SubscriptionStatus prevStatus = subscription.getStatus();
        subscription.setStatus(SubscriptionStatus.EXPIRED);
        subscription.setAutoRenew(false);

        subscriptionRepository.save(subscription);
        invalidateModule28Caches(subscription.getCompanyId());

        publishOutboxEvent(EventType.SUBSCRIPTION_EXPIRED, subscription, correlationId);

        recordAudit(subscription.getCompanyId(), subscriptionId, prevStatus, SubscriptionStatus.EXPIRED,
                "EXPIRY", "EXPIRED", reason != null ? reason : "Grace period or subscription duration exhausted", correlationId);
    }

    @Override
    @Transactional
    public BillingWebhookEventEntity replayWebhookEvent(String eventId, String actor) {
        BillingWebhookEventEntity event = webhookEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found: " + eventId));

        log.info("Operator {} initiating manual replay for webhook event {}", actor, eventId);
        event.setStatus(WebhookProcessingStatus.ACCEPTED);
        event.setFailureCategory(null);
        event.setFailureReason(null);
        webhookEventRepository.saveAndFlush(event);

        return webhookProcessingService.processEvent(eventId);
    }

    private void invalidateModule28Caches(Long companyId) {
        if (companyId == null) return;
        try {
            if (entitlementEvaluationService != null) {
                entitlementEvaluationService.invalidateTenantCache(companyId);
            }
            if (enforcementService != null) {
                enforcementService.invalidateUsageCache(companyId);
            }
        } catch (Exception e) {
            log.warn("Cache invalidation warning for company {}: {}", companyId, e.getMessage());
        }
    }

    private void publishOutboxEvent(EventType eventType, SubscriptionEntity subscription, String correlationId) {
        if (transactionalOutboxService == null || subscription == null) return;
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("subscriptionId", subscription.getId());
            payload.put("companyId", subscription.getCompanyId());
            payload.put("planId", subscription.getPlanId());
            payload.put("status", subscription.getStatus().name());
            payload.put("currentPeriodStart", subscription.getCurrentPeriodStart());
            payload.put("currentPeriodEnd", subscription.getCurrentPeriodEnd());
            payload.put("correlationId", correlationId);

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType.name())
                    .aggregateType("SUBSCRIPTION")
                    .aggregateId(String.valueOf(subscription.getId()))
                    .tenantId(subscription.getCompanyId())
                    .payload(payload)
                    .build();

            transactionalOutboxService.recordEnvelope(envelope);
        } catch (Exception e) {
            log.warn("Outbox publication warning for subscription {}: {}", subscription.getId(), e.getMessage());
        }
    }

    private void recordAudit(Long companyId, Long subscriptionId, SubscriptionStatus prevStatus, SubscriptionStatus newStatus,
                             String discType, String action, String details, String correlationId) {
        try {
            SubscriptionReconciliationAuditEntity audit = SubscriptionReconciliationAuditEntity.builder()
                    .companyId(companyId != null ? companyId : 0L)
                    .subscriptionId(subscriptionId)
                    .previousStatus(prevStatus)
                    .reconciledStatus(newStatus)
                    .discrepancyType(discType)
                    .actionTaken(action)
                    .discrepancyDetails(details)
                    .actor("RECONCILIATION_SERVICE")
                    .correlationId(correlationId)
                    .reconciledAt(LocalDateTime.now())
                    .build();
            auditRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to save reconciliation audit: {}", e.getMessage());
        }
    }
}
