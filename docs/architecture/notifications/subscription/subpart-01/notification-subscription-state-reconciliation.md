# Notification Subscription State Reconciliation Architecture

## 1. Problem Statement & Motivation

Asynchronous event processing over distributed message brokers is subject to network partitions, transient consumer outages, poisoned dead-letter queues, or dropped event envelopes. If an event indicating a subscription cancellation or plan upgrade is lost or delayed, the notification service risks:
- Under-enforcing usage (e.g., continuing to dispatch expensive cellular SMS or webhook traffic for cancelled tenants).
- Over-enforcing usage (e.g., blocking legitimate alerts for a newly upgraded enterprise customer).

To ensure eventual consistency while keeping the billing service authoritative, Module 29 introduces the **Subscription State Reconciliation Service** (`SubscriptionStateReconciliationService`).

---

## 2. Authoritative Billing Contract

The notification service connects to the billing service's internal endpoint:
`GET /internal/billing/subscriptions/{companyId}/status`

The contract returns `AuthoritativeSubscriptionDto`:
```json
{
  "subscriptionId": 9001,
  "companyId": 4001,
  "planCode": "ENTERPRISE",
  "planVersion": 1,
  "status": "ACTIVE",
  "currentPeriodStart": "2026-10-01T00:00:00",
  "currentPeriodEnd": "2026-11-01T00:00:00",
  "cancelEffectiveAt": null,
  "version": 3,
  "updatedAt": "2026-10-31T12:00:00"
}
```

---

## 3. Reconciliation Execution Logic & Version Fencing

```mermaid
flowchart TD
    Start([Reconciliation Triggered]) --> FetchAuth[Query Billing Service /internal/billing/subscriptions/companyId/status]
    FetchAuth -->|Billing Unreachable| PreserveLocal[Preserve Local Projection, Mark BILLING_UNREACHABLE]
    FetchAuth -->|Billing 200 OK| CheckLocal{Local Projection Exists?}
    
    CheckLocal -->|No| CreateMissing[Create Projection from Billing, Status: RECONCILED]
    CheckLocal -->|Yes| CompareVersions{Local Version > Billing Version?}
    
    CompareVersions -->|Yes: Stale Billing Response| SkipLocalNewer[Skip Reconciliation: SKIPPED_LOCAL_NEWER, Preserve Fresh Local State]
    CompareVersions -->|No: Local <= Billing| CheckDelta{State or Plan Differs?}
    
    CheckDelta -->|No Difference| MarkInSync[Mark IN_SYNC, Update lastReconciledAt]
    CheckDelta -->|Difference Detected| ApplyAuthoritative[Update Local Projection to Billing State, Advance Version, Mark RECONCILED]
    
    CreateMissing --> InvalidateCache[Invalidate Entitlement Cache]
    ApplyAuthoritative --> InvalidateCache
    PreserveLocal --> Done([End])
    SkipLocalNewer --> Done
    MarkInSync --> Done
    InvalidateCache --> Done
```

### 3.1 Protection Against Stale Billing Read-Replicas

A critical risk in distributed reconciliation occurs when a user upgrades their plan, the event broker dispatches the event immediately to the notification service, but the reconciliation job queries a lagging billing database read-replica.

To protect against overwriting fresh local updates with stale billing reads:
```java
if (projection.getLastAppliedVersion() != null &&
        auth.getVersion() != null &&
        projection.getLastAppliedVersion() > auth.getVersion()) {
    log.info("Reconciliation skipped for company {}: local applied version ({}) is newer than billing response version ({})",
            companyId, projection.getLastAppliedVersion(), auth.getVersion());
    projection.setLastReconciledAt(now);
    projection.setReconciliationStatus("IN_SYNC_LOCAL_AHEAD");
    projectionRepository.save(projection);
    return ReconciliationResult.skippedLocalNewer(companyId, projection.getLastAppliedVersion(), auth.getVersion());
}
```

---

## 4. Operational Modes

1. **On-Demand Reconciliation**: Executed via REST endpoint `POST /api/v1/subscription-projections/{companyId}/reconcile` upon administrative request or when a customer disputes an entitlement rejection.
2. **Scheduled Stale Projection Sweep**: Executed in bounded batches (default limit 50) targeting records where `last_reconciled_at < NOW() - 24 hours` or `last_reconciled_at IS NULL`.
3. **Resilient Failure Handling**: When billing is unavailable, the local state is preserved to avoid catastrophic denial-of-service across existing tenants (`BILLING_UNREACHABLE`).

