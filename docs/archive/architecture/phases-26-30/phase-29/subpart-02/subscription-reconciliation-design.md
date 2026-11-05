# Module 29 — Subscription Reconciliation Design

## 1. Executive Summary

Despite reliable webhook delivery, real-world distributed architectures experience clock skew, network partition events, missed provider notifications, and manual administrative interventions. Subscription reconciliation ensures that the database state in HirrApp remains strictly synchronized with the authoritative state at payment gateways and recurring mandate providers.

Module 29 implements two complementary reconciliation strategies:
1. **Targeted Reconciliation**: Evaluates a specific subscription, healing local discrepancies, executing pending plan changes, and updating period boundaries.
2. **Global Scheduled Sweep**: Executes periodically (hourly/daily), sweeping all subscriptions in active, expiring, or grace periods to reconcile overdue renewals and heal state drift.

---

## 2. Drift Taxonomy & Healing Rules

| Discrepancy Type | Detected Condition | Automated Healing Action |
|---|---|---|
| `PERIOD_EXPIRED` | `status == ACTIVE`, `currentPeriodEnd < now()`, and no renewal event received. | Check provider mandate. If halted/cancelled, transition local status to `EXPIRED` and invalidate Module 28 caches. If grace period applies, set `PAST_DUE`. |
| `PENDING_DOWNGRADE_MATURED` | `pendingPlanId != null` and `pendingPlanEffectiveDate <= now()`. | Apply scheduled downgrade: swap `planId` and `planVersionId`, clear pending fields, emit `SUBSCRIPTION_PLAN_CHANGED` outbox event, invalidate cache. |
| `PENDING_UPGRADE_MATURED` | `pendingPlanId != null` and `pendingPlanEffectiveDate <= now()`. | Apply scheduled upgrade: swap `planId`, clear pending fields, emit `SUBSCRIPTION_PLAN_CHANGED`, invalidate cache. |
| `CANCEL_SCHEDULED_EXPIRED` | `status == CANCEL_SCHEDULED` and `currentPeriodEnd < now()`. | Finalize cancellation: transition to `CANCELED`, clear recurring mandate, invalidate caches, emit `SUBSCRIPTION_EXPIRED`. |
| `MANDATE_MISMATCH` | Provider recurring mandate is `halted` or `cancelled`, but local subscription is `ACTIVE`. | Align local status with provider state (`EXPIRED` or `CANCELED`), record audit entry, emit outbox event. |
| `TRIAL_EXPIRED` | `status == TRIALING` and `trialEnd < now()`. | If converted with valid payment method, transition to `ACTIVE`; otherwise transition to `EXPIRED`. |

---

## 3. Concurrency Protection & Locking Strategy

To prevent race conditions where a background reconciliation sweep updates a subscription at the exact moment a webhook arrives:
1. **Pessimistic Row Locking**: All reconciliation operations acquire a `PESSIMISTIC_WRITE` lock using `SubscriptionRepository.findByIdForUpdate(subscriptionId)`.
2. **Transaction Isolation**: Updates commit inside an isolated `@Transactional` boundary.
3. **Audit Trail**: Every reconciled field (previous status, new status, discrepancy type, action taken) is persisted to `SubscriptionReconciliationAuditEntity`.

```mermaid
sequenceDiagram
    participant Cron as Reconciliation Scheduler
    participant Svc as SubscriptionReconciliationService
    participant Repo as SubscriptionRepository
    participant DB as PostgreSQL (Locked Row)
    participant Outbox as TransactionalOutboxService
    participant Redis as Redis Cache (Module 28)

    Cron->>Svc: reconcileSubscription(subscriptionId)
    Svc->>Repo: findByIdForUpdate(subscriptionId)
    Repo->>DB: SELECT ... FOR UPDATE
    DB-->>Svc: SubscriptionEntity (Locked)
    
    alt Discrepancy Detected (e.g. Expired Period)
        Svc->>Svc: Update status = EXPIRED, autoRenew = false
        Svc->>Repo: save(subscription)
        Svc->>Redis: Invalidate Tenant & Usage Cache
        Svc->>Outbox: Record SUBSCRIPTION_EXPIRED Event
        Svc->>DB: INSERT INTO billing_subscription_reconciliation_audits
    else No Drift
        Svc->>Svc: Return NO_CHANGE
    end
    DB-->>Cron: Transaction Committed & Lock Released
```

---

## 4. Reconciliation Service Interface

```java
public interface SubscriptionReconciliationService {

    SubscriptionReconciliationResultDto reconcileSubscription(Long subscriptionId, String correlationId);

    ReconciliationRunSummaryDto runGlobalReconciliation(String correlationId);

    void processSubscriptionRenewal(Long subscriptionId, String paymentId, LocalDateTime newPeriodEnd, String correlationId);

    void processSubscriptionUpgrade(Long subscriptionId, Long newPlanId, Integer newVersion, boolean immediate, String actor, String correlationId);

    void processSubscriptionDowngrade(Long subscriptionId, Long newPlanId, Integer newVersion, boolean endOfPeriod, String actor, String correlationId);

    void processSubscriptionCancellation(Long subscriptionId, boolean immediate, String reason, String actor, String correlationId);

    void processSubscriptionExpiry(Long subscriptionId, String reason, String actor, String correlationId);

    void replayWebhookEvent(String eventId, String actor, String correlationId);
}
```

