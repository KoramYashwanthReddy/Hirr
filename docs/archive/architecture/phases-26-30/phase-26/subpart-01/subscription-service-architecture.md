# Module 26 — Subscription Service Architecture

## 1. Executive Summary & Purpose
Module 26 establishes the foundational **Subscription Service, Plan Lifecycle, Billing Integration & Subscription State Management** for HirrApp as part of Phase 6: Subscriptions and Entitlements. It delivers a decoupled microservice architecture within `services/hyrrapp-billing-service` designed for high-concurrency enterprise recruitment workloads.

The service provides:
1. Authoritative subscription domain state machine (`PENDING`, `TRIALING`, `ACTIVE`, `PAST_DUE`, `CANCEL_SCHEDULED`, `CANCELLED`, `EXPIRED`, `SUSPENDED`).
2. Plan lifecycle management with immutable plan snapshot versioning and strict commercial pricing invariants (Free=₹1, Premium=₹5, Pro=₹15).
3. Provider-neutral billing gateway abstraction with `MockBillingProviderGateway` supporting zero-dependency local and integration testing.
4. Transactional Outbox event publishing adhering to `EventEnvelope<T>` contracts.
5. Optimistic concurrency control via Hibernate `@Version` on `CompanySubscription`.
6. Audit trail tracking through immutable `SubscriptionLifecycleHistory`.

```mermaid
graph TD
    Client["Client / Frontend (Vanilla JS)"] -->|HTTPS /api/v1/billing| BC["BillingController"]
    BC -->|Authorize & Isolate| BS["BillingService"]
    BS -->|State Transition Validation| SSM["SubscriptionStateMachine"]
    BS -->|Gateway Abstraction| BPG["BillingProviderGateway"]
    BPG -->|Default Safe Mode| MBPG["MockBillingProviderGateway"]
    BS -->|Optimistic Lock & Versioning| CSR["CompanySubscriptionRepository"]
    BS -->|Audit Log| SLHR["SubscriptionLifecycleHistoryRepository"]
    BS -->|Transactional Outbox| BEP["BillingEventPublisher"]
    BEP --> BOE["BillingOutboxEventRepository"]
    SCH["SubscriptionExpiryScheduler"] -->|Periodic Sweep| BS
    IBC["InternalBillingController"] -->|HMAC Verified Internal RPC| BS
```

## 2. Microservice Topology & Boundaries
- **Service Name:** `hyrrapp-billing-service` (`com.hyrrapp.billing`)
- **Port:** HTTP 8083 (configurable via `BILLING_SERVICE_PORT`)
- **Boundary Rules:**
  - Strict tenant isolation: All company-facing requests validate caller identity against `InternalTenantContext`.
  - Service-to-service internal RPC: All `/internal/billing/**` endpoints require HMAC cryptographic authentication via `InternalServiceSecurityFilter`.
  - Zero AI functionality: Completely rule-based and transactional.

## 3. Core Component Overview
| Component | Responsibility |
| :--- | :--- |
| `CompanySubscription` | Core subscription aggregate with state, validity period, cancellation details, provider references, and `@Version`. |
| `SubscriptionPlan` | Plan definitions with feature flags, commercial price points, and immutable version tags. |
| `SubscriptionStateMachine` | Finite state machine enforcing legal transitions and rejecting illegal state leaps. |
| `SubscriptionLifecycleHistory` | Append-only audit ledger recording every state change, actor, reason, and correlation ID. |
| `BillingProviderGateway` | Provider-neutral interface isolating HirrApp core from third-party payment gateways. |
| `BillingEventPublisher` | Writes canonical `EventEnvelope` events to `billing_outbox_events` in the same database transaction. |
| `SubscriptionExpiryScheduler` | Background scheduler executing expiration sweeps for overdue subscriptions. |

