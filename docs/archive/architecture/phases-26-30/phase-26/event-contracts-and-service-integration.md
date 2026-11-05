# Module 26 — Event Contracts & Service Integration

## 1. Event Contracts & Transactional Outbox
All asynchronous events emitted by `hyrrapp-billing-service` strictly follow the canonical CloudEvents-inspired `EventEnvelope<T>` contract defined in Module 04 / `hyrrapp-common`.

Events are persisted transactionally in the `billing_outbox_events` table before commit. This guarantees **at-least-once delivery** and prevents ghost events or lost notifications during network partitions.

### Canonical Envelope Structure
```json
{
  "eventId": "179ccb73-529c-4200-b0a2-59de139e1e70",
  "eventType": "subscription.cancelled",
  "eventVersion": 1,
  "occurredAt": "2026-10-31T09:27:51.605Z",
  "producer": "hyrrapp-billing-service",
  "correlationId": "corr-uuid-888999",
  "tenantId": 1004,
  "aggregateType": "CompanySubscription",
  "aggregateId": "11",
  "payload": {
    "subscriptionId": 11,
    "companyId": 1004,
    "planCode": "PRO",
    "planVersion": 1,
    "previousStatus": "ACTIVE",
    "newStatus": "CANCELLED",
    "transitionReason": "Account termination",
    "currentPeriodStart": "2026-10-31T09:27:51.600",
    "currentPeriodEnd": "2026-11-30T09:27:51.600",
    "cancelEffectiveAt": "2026-10-31T09:27:51.605",
    "actorId": "SYSTEM"
  }
}
```

## 2. Catalog of Subscription Lifecycle Events
| Event Type | Trigger | Consumer Subsystems |
| :--- | :--- | :--- |
| `subscription.created` | New checkout initiated | Notification Service, Analytics |
| `subscription.activated` | Subscription marked ACTIVE | Jobs Service, Entitlement Service, Notifications |
| `subscription.cancellation-scheduled` | User cancels at period end | Notification Service (retention email), Billing CRM |
| `subscription.cancellation-reversed` | User undoes scheduled cancellation | Notification Service (welcome back) |
| `subscription.cancelled` | Immediate termination | Entitlement Service (revoke quotas), Notifications |
| `subscription.expired` | Subscription lapses past end date | Entitlement Service (quota downgrade to FREE) |
| `subscription.plan-changed` | Plan upgraded or downgraded | Jobs Service, Entitlement Service, Notifications |

