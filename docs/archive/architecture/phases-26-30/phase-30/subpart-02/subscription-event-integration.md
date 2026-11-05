# Module 30 — Subscription Event Integration

## 1. Overview

Policy evaluation decisions are cached to optimize high-throughput operational paths (e.g. high-frequency notification dispatch and candidate list views). Consequently, when a company's subscription state changes upstream, the policy subsystem must invalidate cached evaluations immediately.

Module 30 integrates directly with the domain events emitted by Module 26 (Subscription Lifecycle) and Module 29 (Payment Event Processing & Reconciliation) via Spring Application Events and the Transactional Outbox pattern.

---

## 2. Integrated Event Types

The policy cache invalidation listener monitors the following canonical domain events:

| Event Type | Source Module | Trigger Condition | Policy Impact |
| :--- | :--- | :--- | :--- |
| `SUBSCRIPTION_ACTIVATED` | Module 26 / 29 | Payment captured or checkout session verified. Subscription moves from `PENDING` to `ACTIVE`. | Tenant capabilities transition from unentitled/restricted to fully enabled. Policy cache must be purged. |
| `SUBSCRIPTION_RENEWED` | Module 29 | Periodic recurring charge succeeds. `currentPeriodEnd` extended. | Grace period / past-due restrictions cleared. Cache purged. |
| `SUBSCRIPTION_PLAN_CHANGED` | Module 29 | Upgrade or downgrade applied. Plan ID and/or Plan Version changed. | Canonical feature set expanded or contracted. All cached feature decisions purged. |
| `SUBSCRIPTION_CANCELLED` | Module 26 / 29 | Immediate cancellation requested or term ended without renewal. | If canceled immediately, all non-essential capabilities are denied. Cache purged. |
| `SUBSCRIPTION_EXPIRED` | Module 29 | Subscription period ended without renewal or halted by payment provider. | Moves to `EXPIRED`. Non-essential notifications & recommendations denied. Cache purged. |

---

## 3. Event Processing Architecture

The following diagram illustrates how subscription events propagate from payment reconciliation to policy cache invalidation:

```mermaid
sequenceDiagram
    autonumber
    participant RZP as Payment Provider Webhook
    participant M29_PROC as WebhookEventProcessingService (M29)
    participant M29_REC as SubscriptionReconciliationService (M29)
    participant OUTBOX as Transactional Outbox
    participant LISTENER as SubscriptionPolicyEventListener (M30)
    participant POLICY_SVC as SubscriptionAwarePolicyService (M30)
    participant REDIS as Redis Cache

    alt Webhook Flow
        RZP->>M29_PROC: POST payment.captured / subscription.charged
        M29_PROC->>OUTBOX: emit(SUBSCRIPTION_RENEWED, companyId)
    else Periodic Reconciliation Flow
        M29_REC->>OUTBOX: emit(SUBSCRIPTION_PLAN_CHANGED, companyId)
    end

    OUTBOX->>LISTENER: onSubscriptionDomainEvent(event)
    LISTENER->>POLICY_SVC: handleSubscriptionEvent(companyId, eventType)
    
    rect rgb(255, 240, 245)
        Note over POLICY_SVC,REDIS: Evict Cached Decisions
        POLICY_SVC->>REDIS: DEL policy:eligibility:{companyId}
        POLICY_SVC->>REDIS: SCAN & DEL policy:eval:{companyId}:*
        REDIS-->>POLICY_SVC: Evicted
    end

    Note over POLICY_SVC: Log event processing metric
```

---

## 4. Implementation Details

In `SubscriptionAwarePolicyServiceImpl.java`:

```java
@Override
public void handleSubscriptionEvent(UUID companyId, String eventType) {
    log.info("Processing subscription event '{}' for company '{}': invalidating policy cache", 
            eventType, companyId);
    
    // Purge tenant-level summary cache
    String eligibilityKey = "policy:eligibility:" + companyId;
    redisTemplate.delete(eligibilityKey);

    // Evict all granular policy evaluation keys for this company
    String evalPattern = "policy:eval:" + companyId + ":*";
    Set<String> keys = redisTemplate.keys(evalPattern);
    if (keys != null && !keys.isEmpty()) {
        redisTemplate.delete(keys);
        log.debug("Purged {} cached evaluation keys for company {}", keys.size(), companyId);
    }
}
```

### Fault-Tolerant Cache Degradation
- If Redis is temporarily unreachable or throws an exception during cache deletion, the listener logs a warning but **does not fail the database transaction**.
- Because every cached item has an explicit Time-To-Live (TTL = 10 minutes), any unevicted keys expire automatically, providing eventual consistency.
- High-risk operations (such as company override updates) always execute synchronously against PostgreSQL with immediate cache eviction.

