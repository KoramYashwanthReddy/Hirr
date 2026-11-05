# Notification & Email Microservices — Subscription Lifecycle Event Catalog

## 1. Overview
This catalog formalizes all domain events emitted by the **HirrApp Subscription & Billing Domain** (`hyrrapp-billing-service`) and consumed by the **Notification & Email Ecosystem** (`hyrrapp-notification-service`).

All events are delivered through the canonical CloudEvents-compliant `EventEnvelope<T>` over the messaging topic `hyrrapp.billing.lifecycle.v1`.

---

## 2. Event Catalog Specification

### 2.1 Event: `subscription.activated` (EVT-SUB-001)
- **Business Meaning:** Emitted when a checkout session succeeds and a company workspace subscription transitions to `ACTIVE` status.
- **Producer:** `hyrrapp-billing-service`
- **Primary Consumers:** `hyrrapp-notification-service`, `hyrrapp-company-service`, `hyrrapp-jobs-service`
- **Schema Version:** `1` (Canonical: `1.0.0`)
- **Required Payload Fields:**
  - `subscriptionId` (Long): Unique identifier of the subscription record.
  - `companyId` (Long): Workspace company ID (matches `envelope.tenantId`).
  - `planCode` (String): Active plan tier (`FREE`, `PREMIUM`, `PRO`).
  - `planVersion` (Integer): Plan configuration version snapshot.
  - `newStatus` (String): `"ACTIVE"`.
- **Optional Payload Fields:** `currentPeriodStart`, `currentPeriodEnd`, `billingEmail`, `actorId`.
- **Tenant Context:** `envelope.tenantId = payload.companyId`. Strictly isolated per workspace.
- **Ordering Expectation:** Initial activation must precede plan changes or cancellations. Handled via monotonic `planVersion` and status transition rules.
- **Duplicate Delivery:** Idempotently deduplicated by `(envelope.eventId, consumerName)` in `notification_consumer_inbox`.
- **Consumer Failure Behavior:** Transient failure retried up to 3 times with exponential backoff; poison pills routed to dead-letter state.

---

### 2.2 Event: `subscription.plan-changed` (EVT-SUB-002)
- **Business Meaning:** Emitted when a company changes its subscription plan tier (upgrade or downgrade).
- **Producer:** `hyrrapp-billing-service`
- **Primary Consumers:** `hyrrapp-notification-service`, `hyrrapp-jobs-service`
- **Schema Version:** `1`
- **Required Payload Fields:**
  - `subscriptionId` (Long): Identifier of the updated subscription.
  - `companyId` (Long): Workspace tenant ID.
  - `planCode` (String): New target plan code (e.g. `PRO`).
  - `planVersion` (Integer): Incremented plan version snapshot.
  - `newStatus` (String): Current status (e.g. `"ACTIVE"`).
  - `transitionReason` (String): Narrative description of the tier change.
- **Optional Payload Fields:** `previousStatus`, `billingEmail`, `actorId`.
- **Tenant Context:** Validated against `envelope.tenantId`.
- **Ordering Expectation:** Stale plan change events (where `planVersion <= latestProcessed`) are automatically detected and suppressed by `NotificationConsumerInboxCoordinator`.
- **Duplicate Delivery:** Deduplicated by event ID.
- **Consumer Failure Behavior:** Retried with exponential backoff.

---

### 2.3 Event: `subscription.cancellation-scheduled` (EVT-SUB-003)
- **Business Meaning:** Emitted when a customer requests cancellation effective at the end of the current billing cycle.
- **Producer:** `hyrrapp-billing-service`
- **Primary Consumers:** `hyrrapp-notification-service`
- **Schema Version:** `1`
- **Required Payload Fields:**
  - `subscriptionId` (Long)
  - `companyId` (Long)
  - `planCode` (String)
  - `newStatus` (String): `"CANCEL_SCHEDULED"`
  - `cancelEffectiveAt` (LocalDateTime): Date/time when access will terminate.
- **Optional Payload Fields:** `transitionReason`, `actorId`.
- **Tenant Context:** Validated against `envelope.tenantId`.
- **Ordering Expectation:** Can be followed by `subscription.cancellation-reversed` or `subscription.expired`.
- **Duplicate Delivery:** Deduplicated via consumer inbox.

---

### 2.4 Event: `subscription.cancellation-reversed` (EVT-SUB-004)
- **Business Meaning:** Emitted when a customer revokes a scheduled cancellation before the period ends, restoring active auto-renewal.
- **Producer:** `hyrrapp-billing-service`
- **Primary Consumers:** `hyrrapp-notification-service`
- **Schema Version:** `1`
- **Required Payload Fields:**
  - `subscriptionId` (Long)
  - `companyId` (Long)
  - `planCode` (String)
  - `newStatus` (String): `"ACTIVE"`
  - `previousStatus` (String): `"CANCEL_SCHEDULED"`
- **Optional Payload Fields:** `transitionReason`, `actorId`.
- **Tenant Context:** Validated against `envelope.tenantId`.
- **Ordering Expectation:** Must follow a `CANCEL_SCHEDULED` state.
- **Duplicate Delivery:** Deduplicated via consumer inbox.

---

### 2.5 Event: `subscription.cancelled` (EVT-SUB-005)
- **Business Meaning:** Emitted when a subscription is cancelled immediately, terminating active entitlements on the spot.
- **Producer:** `hyrrapp-billing-service`
- **Primary Consumers:** `hyrrapp-notification-service`, `hyrrapp-jobs-service`
- **Schema Version:** `1`
- **Required Payload Fields:**
  - `subscriptionId` (Long)
  - `companyId` (Long)
  - `planCode` (String)
  - `newStatus` (String): `"CANCELLED"`
  - `transitionReason` (String): Reason recorded for cancellation.
- **Optional Payload Fields:** `cancelEffectiveAt`, `actorId`.
- **Tenant Context:** Validated against `envelope.tenantId`.
- **Ordering Expectation:** Terminal state. Any subsequent events for this subscription ID without a new checkout are invalid.
- **Duplicate Delivery:** Deduplicated via consumer inbox.

---

### 2.6 Event: `subscription.expired` (EVT-SUB-006)
- **Business Meaning:** Emitted by the expiration background scheduler when an active subscription passes its grace period without renewal.
- **Producer:** `hyrrapp-billing-service`
- **Primary Consumers:** `hyrrapp-notification-service`, `hyrrapp-jobs-service`
- **Schema Version:** `1`
- **Required Payload Fields:**
  - `subscriptionId` (Long)
  - `companyId` (Long)
  - `planCode` (String)
  - `newStatus` (String): `"EXPIRED"`
  - `transitionReason` (String): `"Current period expired past currentPeriodEnd"`
- **Optional Payload Fields:** `currentPeriodEnd`, `actorId`.
- **Tenant Context:** Validated against `envelope.tenantId`.
- **Ordering Expectation:** Terminal state for the current billing cycle.
- **Duplicate Delivery:** Deduplicated via consumer inbox.

---

## 3. Summary Matrix

| Event Code | Event Type | Producer | Aggregate | Key Payload Fields | Target Notification Type |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **EVT-SUB-001** | `subscription.activated` | `hyrrapp-billing-service` | `CompanySubscription` | `subscriptionId, companyId, planCode, newStatus` | `SUBSCRIPTION_ACTIVATED` |
| **EVT-SUB-002** | `subscription.plan-changed` | `hyrrapp-billing-service` | `CompanySubscription` | `subscriptionId, companyId, planCode, planVersion` | `SUBSCRIPTION_UPDATED` |
| **EVT-SUB-003** | `subscription.cancellation-scheduled`| `hyrrapp-billing-service` | `CompanySubscription` | `subscriptionId, companyId, cancelEffectiveAt` | `SUBSCRIPTION_CANCELLED` |
| **EVT-SUB-004** | `subscription.cancellation-reversed` | `hyrrapp-billing-service` | `CompanySubscription` | `subscriptionId, companyId, newStatus` | `SUBSCRIPTION_UPDATED` |
| **EVT-SUB-005** | `subscription.cancelled` | `hyrrapp-billing-service` | `CompanySubscription` | `subscriptionId, companyId, transitionReason` | `SUBSCRIPTION_CANCELLED` |
| **EVT-SUB-006** | `subscription.expired` | `hyrrapp-billing-service` | `CompanySubscription` | `subscriptionId, companyId, currentPeriodEnd` | `SUBSCRIPTION_EXPIRED` |

