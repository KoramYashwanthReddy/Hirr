# Notification Subscription Event Processing Architecture

## 1. Executive Summary

In HirrApp's microservices architecture, the Notification & Email Microservice must react promptly to company subscription lifecycle transitions (such as activation, plan upgrade/downgrade, cancellation, and expiration) to guarantee that notification features, quotas, rate limits, and delivery channels match active entitlements.

Direct synchronous coupling between the billing service and notification service during customer billing events introduces availability risks, latency spikes, and cascading failures. Module 29 establishes an asynchronous, resilient subscription event-processing pipeline that consumes canonical subscription lifecycle events, verifies authenticity, applies version-fenced projection updates, and invalidates in-memory entitlement caches.

---

## 2. Event Ingestion Pipeline

The subscription lifecycle event ingestion pipeline adheres to the canonical message broker architecture established in Module 09 and Module 26.

```mermaid
sequenceDiagram
    participant Billing as Billing Microservice
    participant Broker as Event Broker (Kafka / hyrrapp.billing.lifecycle.v1)
    participant Consumer as NotificationDomainEventConsumer
    participant Inbox as NotificationConsumerInboxCoordinator
    participant Processor as SubscriptionLifecycleEventProcessor
    participant Projection as CompanySubscriptionProjectionRepository
    participant Cache as DefaultSubscriptionEntitlementClient

    Billing->>Broker: Publish EventEnvelope<SubscriptionLifecycleEventPayload>
    Broker->>Consumer: Deliver EventEnvelope
    Consumer->>Consumer: Validate Producer & Schema Version
    Consumer->>Inbox: executeIdempotently(eventId, consumerName, aggregateVersion)
    Inbox->>Processor: processLifecycleEvent(...)
    Processor->>Processor: Verify Aggregate Version Fencing (v_event > v_applied)
    Processor->>Projection: Upsert CompanySubscriptionProjection
    Processor->>Cache: invalidateCache(companyId)
    Inbox-->>Consumer: Ack / Deduplication Recorded
```

### 2.1 Supported Event Types

The notification service ingests canonical events from topic `hyrrapp.billing.lifecycle.v1`:

| Event Type | Transition Trigger | Notification Projection Action |
| :--- | :--- | :--- |
| `subscription.activated` | Initial payment or trial activation | Upsert projection, set `status='ACTIVE'`, `subscriptionActive=true`, calculate feature set |
| `subscription.plan-changed` | Upgrade, downgrade, or plan switch | Update `planCode`, `planVersion`, recompute `entitledFeatures`, advance version |
| `subscription.cancellation-scheduled` | Churn scheduled at period end | Retain `subscriptionActive=true`, set `cancelEffectiveAt` |
| `subscription.cancellation-reversed` | Retention of churned customer | Clear `cancelEffectiveAt`, set `status='ACTIVE'`, `subscriptionActive=true` |
| `subscription.cancelled` | Immediate termination | Set `status='CANCELLED'`, `subscriptionActive=false`, invalidate cache |
| `subscription.resumed` | Reactivation from suspension | Set `status='ACTIVE'`, `subscriptionActive=true`, re-enable features |
| `subscription.expired` | Term concluded without renewal | Set `status='EXPIRED'`, `subscriptionActive=false`, revoke premium features |

---

## 3. Producer Security & Schema Contract Governance

To prevent spoofed, cross-tenant, or malformed subscription events from altering notification policies:

1. **Producer Whitelisting**: Events must originate from an approved producer identity (`billing`, `billing-service`, `hyrrapp-billing-service`).
2. **Schema Versioning**: Canonical envelopes enforce `eventVersion` validation (`1 <= eventVersion <= 2`).
3. **Tenant Context Boundary Enforcement**: When `InternalTenantContext` is bound, envelope `tenantId` must strictly match the bound company context. Any discrepancy aborts processing immediately.
4. **Payload Privilege Sanitization**: Administrative override flags (`role`, `isAdmin`, `rawToken`) are stripped prior to mapping into domain structures.

---

## 4. Cache Invalidation and Propagation

When an event transitions the subscription state:
- The `SubscriptionLifecycleEventProcessor` persists the updated projection in `notification_subscription_projections`.
- It immediately invokes `entitlementClient.invalidateCache(companyId)`.
- Subsequent authorization or rate-limit checks via Module 28's `NotificationEntitlementEnforcer` instantly reload the newly applied projection without serving stale allowances.

