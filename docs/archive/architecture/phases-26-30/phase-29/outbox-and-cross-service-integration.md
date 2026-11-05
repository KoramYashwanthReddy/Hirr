# Module 29 — Outbox and Cross-Service Integration

## 1. Executive Summary

As HirrApp migrates from a modular monolith toward independently deployable microservices, distributed transactions across subscription management, notification delivery, audit logging, and entitlement enforcement cannot rely on distributed two-phase commits (2PC) or dual-write strategies.

Module 29 leverages the **Transactional Outbox Pattern** (Module 15 / Module 24 foundation) to guarantee that all downstream domain events are saved in the same local ACID transaction as the subscription state change. A reliable background relay polls `transactional_outbox` and delivers messages to Redis/Kafka brokers with at-least-once delivery guarantees.

---

## 2. Event Envelope & Integration Contracts

All integration events emitted by Module 29 conform to the canonical `EventEnvelope<T>` schema established in Module 04 and Module 15:

```json
{
  "eventId": "d13e9a4f-8012-4f19-a472-a0b73c24cf1b",
  "eventType": "SUBSCRIPTION_RENEWED",
  "eventVersion": 1,
  "occurredAt": "2026-10-31T16:20:00Z",
  "producer": "billing-service",
  "correlationId": "corr-renew-04",
  "tenantId": 1001,
  "aggregateType": "SUBSCRIPTION",
  "aggregateId": "55",
  "payload": {
    "companyId": 1001,
    "planId": 10,
    "status": "ACTIVE",
    "currentPeriodStart": "2026-10-01T00:00:00",
    "currentPeriodEnd": "2026-11-01T00:00:00",
    "correlationId": "corr-renew-04"
  },
  "metadata": {}
}
```

### 2.1 Emitted Event Catalog

| Event Type | Triggering Condition | Consuming Domains / Modules |
|---|---|---|
| `SUBSCRIPTION_ACTIVATED` | First-time subscription purchase or trial conversion succeeds. | Module 23 (Inbox/Notifications), Module 28 (Entitlements), Module 30 (Policies). |
| `SUBSCRIPTION_RENEWED` | Periodic renewal payment captured; period end advanced. | Module 23 (Renewal receipt email), Module 28 (Quota reset), Billing backoffice. |
| `SUBSCRIPTION_PLAN_CHANGED`| Plan upgrade or downgrade becomes active. | Module 23 (Plan change notice), Module 28 (Cache flush), Module 30 (Recommendation engine). |
| `SUBSCRIPTION_CANCELLED` | Scheduled or immediate cancellation requested. | Module 23 (Cancellation confirmation), Module 24 (Dunning cancellation). |
| `SUBSCRIPTION_EXPIRED` | Billing period lapsed without renewal. | Module 23 (Account expired notice), Module 28 (Lockout), Module 30. |

---

## 3. Module 28 Cache Invalidation Handshake

Whenever a subscription changes state, Module 28's runtime enforcement caches in Redis must be immediately purged to prevent stale access:

```mermaid
sequenceDiagram
    participant Webhook as Webhook / Reconciliation Svc
    participant DB as PostgreSQL
    participant Outbox as Transactional Outbox
    participant EvalSvc as RecruitmentEntitlementEvaluationService (M27)
    participant EnfSvc as RecruitmentEntitlementEnforcementService (M28)
    participant Redis as Redis Cache Cluster

    Webhook->>DB: UPDATE subscriptions SET status = 'EXPIRED' ...
    Webhook->>Outbox: INSERT INTO transactional_outbox (SUBSCRIPTION_EXPIRED)
    
    rect rgb(240, 248, 255)
    note right of Webhook: Synchronous Invalidation Handshake
    Webhook->>EvalSvc: invalidateTenantCache(companyId)
    EvalSvc->>Redis: DEL entitlement:tenant:1001
    Webhook->>EnfSvc: invalidateUsageCache(companyId)
    EnfSvc->>Redis: DEL entitlement:usage:1001:*
    end

    Webhook-->>DB: COMMIT TRANSACTION
```

1. `invalidateTenantCache(companyId)` clears the evaluated plan features and limits cache.
2. `invalidateUsageCache(companyId)` clears all in-memory usage quota counters and reservations, forcing the next recruitment action to re-hydrate from authoritative database records.

