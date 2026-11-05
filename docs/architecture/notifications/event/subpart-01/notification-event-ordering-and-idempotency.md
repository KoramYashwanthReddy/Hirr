# Notification Event Ordering, Version Fencing & Idempotency Architecture

## 1. Challenges in Distributed Event Delivery

In distributed message brokers (such as Apache Kafka or RabbitMQ), message delivery is guaranteed to be **at-least-once**. This introduces three distinct failure modes:
1. **Duplicate Events**: The same event envelope is redelivered due to network timeouts or consumer restarts.
2. **Out-of-Order Events**: A network hiccup or parallel partition processing causes an older `subscription.cancelled` event to arrive after a newer `subscription.resumed` event.
3. **Stale Events**: An event emitted hours or days ago by an unpaused backlog arrives after a newer authoritative state has already been applied.

Applying out-of-order or duplicate events blindly corrupts tenant state and revokes legitimate notification entitlements.

---

## 2. Multi-Tiered Defense Model

Module 29 implements a multi-tier defense architecture ensuring strict ordering and idempotency:

```mermaid
flowchart TD
    Event[Incoming Subscription Event Envelope] --> Tier1{Tier 1: Consumer Inbox Deduplication}
    Tier1 -->|Duplicate eventId + consumerName| SuppressDup[Suppress & Acknowledge without Execution]
    Tier1 -->|First Delivery| Tier2{Tier 2: Aggregate Version Fencing}
    
    Tier2 -->|eventVersion <= lastAppliedVersion| SuppressStale[Suppress as Stale: No State Mutation]
    Tier2 -->|eventVersion > lastAppliedVersion| Tier3{Tier 3: Timestamp Sanity Check}
    
    Tier3 -->|eventTimestamp < lastAppliedTimestamp - 1s| SuppressOOO[Suppress as Out-of-Order]
    Tier3 -->|Valid Ordering| Apply[Apply Mutation to Local Projection]
    
    Apply --> Advance[Advance lastAppliedVersion & lastAppliedEventId]
    Advance --> Invalidate[Invalidate Entitlement Cache]
```

---

## 3. Tier 1: Consumer Inbox Deduplication

Module 10 introduced the `notification_consumer_inbox` table. In Module 29, the consumer name is defined as:
`CONSUMER_NAME = "hyrrapp-notification-service.subscription-lifecycle-processor"`

When an event arrives:
1. The coordinator checks if `(eventId, consumerName)` exists.
2. If already processed, the action lambda is skipped, returning `Optional.empty()`.
3. If new, the transaction locks the inbox row, executes the state update, and marks the record `PROCESSED`.

---

## 4. Tier 2: Aggregate Version Fencing

Every subscription state modification increments the subscription aggregate version in the billing domain (`aggregateVersion` or `planVersion`).

When `SubscriptionLifecycleEventProcessor` processes an event:
```java
if (projection.getLastAppliedVersion() != null && eventVersion <= projection.getLastAppliedVersion()) {
    log.info("Suppressing stale subscription event [id={}, type={}] for company {} (incoming v{} <= applied v{})",
            eventId, eventType, companyId, eventVersion, projection.getLastAppliedVersion());
    return false;
}
```

This guarantees:
- An older event ($v \le v_{\text{applied}}$) can **never** overwrite a newer applied state.
- Event version monotonicity is strictly maintained across all broker partitions and restarts.

---

## 5. Tier 3: Wall-Clock Timestamp Sanity Verification

As a secondary safeguard against corrupt version counters, event occurrence timestamps (`occurredAt`) are verified against `projection.lastAppliedEventTimestamp`:
```java
if (projection.getLastAppliedEventTimestamp() != null &&
        eventTime.isBefore(projection.getLastAppliedEventTimestamp().minusSeconds(1))) {
    log.info("Suppressing out-of-order subscription event [id={}, type={}] for company {} (incoming timestamp {} < applied {})",
            eventId, eventType, companyId, eventTime, projection.getLastAppliedEventTimestamp());
    return false;
}
```
A 1-second tolerance window accommodates minor clock skew between distributed cluster nodes.

