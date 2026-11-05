# Module 29 — Payment Event Processing Architecture

## 1. Executive Summary

Module 29 establishes the asynchronous, event-driven payment event processing and subscription reconciliation architecture for HirrApp's recruitment platform. While Module 26 established the subscription entities and plan lifecycles, Module 27 introduced dynamic feature plan building, and Module 28 enforced runtime entitlements across the 8 recruitment capabilities, Module 29 is responsible for the financial correctness, state transitions, payment provider webhook ingestion, periodic reconciliation, and distributed resilience across subscription lifecycles.

The core tenet of Module 29 is **server-authoritative truth**:
1. Client-side browser signals (such as Razorpay modal callbacks) are strictly unverified hints. No subscription may ever be activated, upgraded, or renewed solely from frontend claims.
2. Ingestion of payment provider webhooks uses cryptographic HMAC-SHA256 signature verification in constant-time comparison, fail-closed secret resolution, payload size and schema validation, and durable database-backed inbox persistence before acknowledging the provider (HTTP 200).
3. Subscription state machine transitions (activation, renewal, upgrades, downgrades, cancellations, expirations, and disputes) execute in transactional isolation with strict accounting invariants.
4. Periodic and on-demand reconciliation engines detect and heal drift between local database records and external payment provider states.
5. All downstream notifications, cache invalidations, and inter-service synchronizations are propagated via a Transactional Outbox pattern, guaranteeing at-least-once delivery without distributed two-phase commits.

In strict adherence to project guardrails, entitlements governed by subscriptions apply exclusively to the **8 canonical recruitment capabilities** (`APPLICATION_PIPELINE`, `ADVANCED_SCREENING`, `INTERVIEW_SCHEDULING`, `INTERVIEW_EVALUATION_SCORECARDS`, `HIRING_DECISION_WORKFLOW`, `OFFER_MANAGEMENT`, `CANDIDATE_RECRUITER_MESSAGING`, `RECRUITMENT_ANALYTICS`), with **zero job-posting quotas, zero advertising promotions, and zero artificial intelligence (AI) mechanisms**.

---

## 2. Architectural Topology & Event Processing Pipeline

The diagram below illustrates the end-to-end architecture from external payment webhook receipt to internal subscription reconciliation, cache invalidation, and transactional outbox emission:

```mermaid
flowchart TD
    subgraph External Provider
        RZP[Razorpay Webhook Dispatcher]
    end

    subgraph Ingestion Layer
        WCG[Webhook Gateway / Controller]
        SEC[HMAC-SHA256 Signature Verification]
        INBOX[(billing_webhook_events Inbox)]
    end

    subgraph Processing & State Machine Layer
        PROC[WebhookEventProcessingService]
        TXN[Authoritative Payment Verification]
        SUB_SM[Subscription State Machine]
        AUDIT[(billing_subscription_reconciliation_audits)]
    end

    subgraph Downstream & Reconciliation Layer
        OUTBOX[(transactional_outbox)]
        REDIS[(Redis Cache - M28 Entitlements)]
        CRON[Reconciliation Scheduler / Targeted API]
    end

    RZP -->|POST /api/v1/billing/webhooks/razorpay| WCG
    WCG --> SEC
    SEC -->|Invalid Signature| E400[Reject 400 Bad Request]
    SEC -->|Valid Signature| INBOX
    INBOX -->|HTTP 200 Acknowledged| RZP

    INBOX -->|Event Poller / Immediate Async| PROC
    PROC --> TXN
    TXN -->|Status Check & Amount Match| SUB_SM
    SUB_SM -->|Pessimistic Lock findByIdForUpdate| SUB_SM
    SUB_SM --> AUDIT
    SUB_SM -->|Emit Event| OUTBOX
    SUB_SM -->|Invalidate Tenant & Usage Cache| REDIS

    CRON -->|Hourly Drift Sweep / On-Demand| PROC
```

---

## 3. High-Level System Components

### 3.1 Webhook Ingestion Service (`WebhookIngestionServiceImpl`)
- Intercepts raw HTTP request bodies prior to JSON deserialization.
- Resolves the provider secret securely from `BillingSettingEntity` or environment variable `RAZORPAY_WEBHOOK_SECRET`. If unconfigured, execution fails closed with HTTP 400.
- Verifies `X-Razorpay-Signature` using RFC 2104 HMAC-SHA256 and constant-time byte comparison (`MessageDigest.isEqual`).
- Validates payload size (capped at 256 KB) and parses the provider event ID (`evt_*`).
- Checks for duplicate delivery: if the event exists in `billing_webhook_events`, it acknowledges with HTTP 200 without duplicate execution.
- Inserts new event into `billing_webhook_events` with status `ACCEPTED` before dispatching processing.

### 3.2 Webhook Event Processing Engine (`WebhookEventProcessingServiceImpl`)
- Routes events based on canonical provider event types:
  - `payment.captured`: Validates transaction amount and currency, marks transaction `SUCCEEDED`, verifies checkout session, activates or renews subscription.
  - `payment.failed`: Records failure reason, moves transaction to `FAILED`, leaves subscription in previous state or triggers dunning.
  - `subscription.charged` / `subscription.renewed`: Advances `currentPeriodEnd`, resets `retryCount` to 0, updates `lastSuccessfulRenewalDate`.
  - `subscription.updated`: Handles plan upgrades or downgrades. Immediate upgrades switch `planId` and `planVersionId` immediately; scheduled updates set `pendingPlanId` and `pendingPlanEffectiveDate`.
  - `subscription.cancelled`: Sets `CANCEL_SCHEDULED` (if at period end) or `CANCELED` (if immediate).
  - `subscription.halted` / `subscription.expired`: Marks subscription `EXPIRED`, resets `autoRenew = false`.
  - `dispute.created` / `dispute.lost`: Flags event `RECONCILIATION_REQUIRED` for compliance investigation.

### 3.3 Subscription Reconciliation Engine (`SubscriptionReconciliationServiceImpl`)
- Performs dual-mode reconciliation:
  1. **Targeted Reconciliation**: Evaluates a specific subscription, checking period expiry, pending plan transitions, or provider mandate status.
  2. **Global Reconciliation Sweep**: Sweeps active and expiring subscriptions, identifying discrepancies between local DB and provider states.
- Applies pessimistic row locking (`findByIdForUpdate`) during reconciliation to prevent race conditions with concurrent webhooks.
- Persists detailed audit records in `billing_subscription_reconciliation_audits`.
- Publishes integration events to `TransactionalOutboxService` (`SUBSCRIPTION_RENEWED`, `SUBSCRIPTION_PLAN_CHANGED`, `SUBSCRIPTION_CANCELLED`, `SUBSCRIPTION_EXPIRED`).
- Handshakes with Module 28 to invalidate Redis cache:
  - `RecruitmentEntitlementEvaluationService.invalidateTenantCache(companyId)`
  - `RecruitmentEntitlementEnforcementService.invalidateUsageCache(companyId)`

---

## 4. Key Architectural Decisions (ADRs)

| ADR ID | Decision Title | Status | Context & Rationale |
|---|---|---|---|
| **ADR-29-01** | Raw Body Signature Verification | ACCEPTED | Calculating HMAC-SHA256 over deserialized/re-serialized JSON introduces whitespace and key ordering drift. Raw bytes are preserved and verified directly. |
| **ADR-29-02** | Inbox Pattern for Webhook Ingestion | ACCEPTED | Payment gateways expect HTTP 200 acknowledgments within 5 seconds. Durable persistence to `billing_webhook_events` decouples network acknowledgment from heavy business logic and provides replayability. |
| **ADR-29-03** | Fail-Closed Webhook Secret Resolution | ACCEPTED | If no webhook secret is configured in the database or environment, the ingestion endpoint must return HTTP 400 rather than bypassing verification. |
| **ADR-29-04** | Pessimistic Locking on Subscription Transitions | ACCEPTED | Concurrent webhooks (e.g., `payment.captured` and `subscription.charged`) or background reconciliation runs must not interleave updates. `PESSIMISTIC_WRITE` locks the subscription row. |
| **ADR-29-05** | Transactional Outbox for Side Effects | ACCEPTED | Outbox records are inserted in the exact database transaction as the subscription update, ensuring guaranteed event emission without distributed transactions. |
| **ADR-29-06** | Cross-Module Cache Handshake | ACCEPTED | Any state change immediately invalidates Module 28's cached entitlements and quota counters in Redis, preventing stale access grants. |

