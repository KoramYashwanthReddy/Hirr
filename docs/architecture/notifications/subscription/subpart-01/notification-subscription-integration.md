# Notification & Email Microservices — Subscription Integration & Boundary Architecture

## 1. Executive Summary & Purpose
The **HirrApp Subscription & Monetization Domain** and the **Notification & Email Microservices Ecosystem** have distinct functional responsibilities:
- **`hyrrapp-billing-service`** owns the subscription lifecycle, billing state machine, commercial plan definitions, quota entitlement evaluations, and payment gateway interactions.
- **`hyrrapp-notification-service`** owns notification creation, user preferences, multi-channel dispatch (email, in-app, SMS, push), template rendering, and delivery status tracking.
- **`hyrrapp-gateway`** provides edge routing and JWT verification, remaining strictly agnostic of subscription business logic.

This document establishes the **Subscription-to-Notification Integration Architecture (Module 26)**, ensuring that notifications react to commercial lifecycle events asynchronously without tight runtime coupling, database sharing, or duplication of domain logic.

---

## 2. Service Responsibility & Domain Ownership Matrix

```mermaid
flowchart LR
    subgraph BillingDomain["Billing & Subscriptions Domain (hyrrapp-billing-service)"]
        SubModel["CompanySubscription Entity"]
        StateMachine["SubscriptionStateMachine"]
        Outbox["BillingOutboxEvent Table"]
        BillPub["BillingEventPublisher"]
    end

    subgraph MessagingSubsystem["Enterprise Message Bus (Kafka / AMQP)"]
        Topic["Topic: hyrrapp.billing.lifecycle.v1"]
    end

    subgraph NotificationDomain["Notification Ecosystem (hyrrapp-notification-service)"]
        InboxCoord["NotificationConsumerInboxCoordinator<br/>(Deduplication & Aggregate Sequencing)"]
        EventConsumer["NotificationDomainEventConsumer"]
        NotifService["NotificationService & Engine"]
        NotifDB["PostgreSQL notification_db"]
    end

    SubModel --> StateMachine
    StateMachine -->|State Change| Outbox
    Outbox --> BillPub
    BillPub -->|Publish EventEnvelope| Topic
    Topic -->|Asynchronous Event Consumption| InboxCoord
    InboxCoord --> EventConsumer
    EventConsumer --> NotifService
    NotifService --> NotifDB
```

| Architectural Responsibility | Authoritative Service Owner | Mechanism / Technology | Invariant / Boundary Rule |
| :--- | :--- | :--- | :--- |
| **Subscription State & Transitions** | `hyrrapp-billing-service` | `CompanySubscription`, `SubscriptionStateMachine` | Authoritative database owner; zero direct foreign DB updates. |
| **Commercial Plan Catalog** | `hyrrapp-billing-service` | `SubscriptionPlanRepository` | Free (₹1), Premium (₹5), Pro (₹15) pricing and quotas. |
| **Lifecycle History Audit** | `hyrrapp-billing-service` | `SubscriptionLifecycleHistoryRepository` | Monotonic state transition audit log with actor ID. |
| **Event Publication & Outbox** | `hyrrapp-billing-service` | `BillingOutboxEventRepository`, `BillingEventPublisher` | Guaranteed transactional persistence before broker handoff. |
| **Event Contracts & Schemas** | `hyrrapp-common` | `EventEnvelope<SubscriptionLifecycleEventPayload>` | Versioned canonical payload; zero entity leakage. |
| **Consumer Inbox & Deduplication**| `hyrrapp-notification-service` | `NotificationConsumerInboxCoordinator` | Deduplication by `(eventId, consumerName)` and monotonic aggregate version. |
| **Recipient Resolution** | `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | Resolves tenant company admin or billing contact email safely. |
| **Notification Persistence & State**| `hyrrapp-notification-service`| `NotificationRepository`, `Notification` | Owned within notification schema; zero billing state modified. |
| **Email Delivery Transport** | `hyrrapp-notification-service` | `EmailNotificationService`, SMTP adapter | Asynchronous simulated/live SMTP with bounded timeouts. |

---

## 3. Communication Strategy: Synchronous vs. Asynchronous

### 3.1 Asynchronous Event-Driven Decoupling (Default)
All subscription lifecycle events (`subscription.activated`, `subscription.plan-changed`, `subscription.cancelled`, `subscription.cancellation-scheduled`, `subscription.cancellation-reversed`, `subscription.resumed`, `subscription.expired`) are communicated exclusively via asynchronous event streams.
- **Why**: Prevents downstream notification service downtime or slow SMTP relays from blocking user checkout transactions, plan upgrades, or automated subscription expiry sweeps.
- **Broker Channel**: Carried over `hyrrapp.billing.lifecycle.v1` encapsulated in canonical `EventEnvelope`.

### 3.2 Synchronous Fallback / Entitlements Query (Read-Only)
When an upstream service (such as Job Service or Notification Policy Engine in later modules) needs live quota verification:
- Internal REST API: `GET /internal/billing/entitlements/{companyId}`
- Secured by internal service HMAC tokens (`X-Internal-Service`, `X-Internal-Signature`, `X-Timestamp`, `X-Nonce`) and bounded by `ResilientInternalExecutor` (2000ms connect, 4000ms read timeout, circuit breaker protected).

---

## 4. Supported Lifecycle Workflows

1. **Subscription Creation & Initial Activation (`subscription.activated`):**
   - Triggered upon successful checkout session completion.
   - Transitions subscription to `ACTIVE`.
   - Notification consumer receives event, checks company tenant identity, and creates a `SUBSCRIPTION_ACTIVATED` notification addressed to the company's billing administrator.
2. **Plan Change & Upgrade/Downgrade (`subscription.plan-changed`):**
   - Triggered when a workspace switches commercial tiers (e.g. STARTER to PRO).
   - Generates a `SUBSCRIPTION_UPDATED` notification detailing the new plan tier and feature limits.
3. **Cancellation Scheduled (`subscription.cancellation-scheduled`):**
   - Triggered when user cancels with `immediate=false` (cancel at period end).
   - Entitlement remains active until period end; generates a `SUBSCRIPTION_CANCELLED` notification specifying scheduled effective date.
4. **Cancellation Reversed (`subscription.cancellation-reversed`):**
   - Reverses pending cancellation and restores auto-renew status.
   - Generates a `SUBSCRIPTION_UPDATED` notification confirming renewal restoration.
5. **Immediate Cancellation (`subscription.cancelled`):**
   - Immediately terminates subscription and entitlements.
   - Generates a `SUBSCRIPTION_CANCELLED` notification with the cancellation reason.
6. **Subscription Expiration (`subscription.expired`):**
   - Background expiration scheduler sweeps past-due subscriptions.
   - Generates a `SUBSCRIPTION_EXPIRED` notification informing the tenant that features have reverted to the Free tier.

---

## 5. Security & Isolation Boundaries
1. **Tenant Integrity:** Every subscription event is stamped with `tenantId` (the workspace's company ID). The consumer strictly rejects any message where the envelope `tenantId` does not match the payload `companyId`.
2. **Producer Whitelist:** Only approved internal producers (`hyrrapp-billing-service`, `billing-service`) are accepted; messages from unauthorized sources are logged and immediately discarded.
3. **Zero PII & Secret Leakage:** Event payloads carry minimal references (`subscriptionId`, `companyId`, `planCode`, `newStatus`, `transitionReason`). Credit card tokens, payment provider secrets, and internal administrative notes are excluded.

