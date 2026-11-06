package com.hyrrapp.modules.billing.reconciliation;

import com.hyrrapp.modules.billing.reconciliation.dto.ReconciliationRunSummaryDto;
import com.hyrrapp.modules.billing.reconciliation.dto.SubscriptionReconciliationResultDto;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;

import java.time.LocalDateTime;
import java.util.List;

public interface SubscriptionReconciliationService {

    /**
     * Executes targeted reconciliation for a specific company's subscription against
     * provider records, detected discrepancies, and internal state machine invariants.
     */
    SubscriptionReconciliationResultDto reconcileCompanySubscription(Long companyId, boolean dryRun, String actor, String correlationId);

    /**
     * Executes global scheduled or on-demand reconciliation run across all eligible subscriptions.
     */
    ReconciliationRunSummaryDto reconcileAllSubscriptions(boolean dryRun, String actor, String correlationId);

    /**
     * Retrieves the audit history of reconciliation adjustments for a given company.
     */
    List<SubscriptionReconciliationAuditEntity> getCompanyReconciliationHistory(Long companyId);

    /**
     * Processes a verified subscription renewal from payment provider, advancing the billing cycle
     * and publishing a SUBSCRIPTION_RENEWED domain event.
     */
    void processSubscriptionRenewal(Long subscriptionId, String providerPaymentId, LocalDateTime newPeriodEnd, String correlationId);

    /**
     * Confirms and activates a subscription plan upgrade following verified payment evidence.
     */
    void processSubscriptionUpgrade(Long subscriptionId, Long newPlanId, Long newPlanVersionId, boolean immediate, String actor, String correlationId);

    /**
     * Confirms and schedules or applies a subscription plan downgrade.
     */
    void processSubscriptionDowngrade(Long subscriptionId, Long newPlanId, Integer newVersion, boolean endOfPeriod, String actor, String correlationId);

    /**
     * Processes a subscription cancellation, either immediately or scheduled at period end.
     */
    void processSubscriptionCancellation(Long subscriptionId, boolean immediate, String reason, String actor, String correlationId);

    /**
     * Processes subscription expiration upon grace period exhaustion or non-renewing period end.
     */
    void processSubscriptionExpiry(Long subscriptionId, String reason, String actor, String correlationId);

    /**
     * Replays a previously ingested or failed webhook event under authorized operator control.
     */
    BillingWebhookEventEntity replayWebhookEvent(String eventId, String actor);
}

