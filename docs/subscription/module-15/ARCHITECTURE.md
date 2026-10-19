# HIRRAPP — MODULE 15: ARCHITECTURE

## Idempotent Payment Processing & Duplicate-Request Protection Engine

---

## 1. Executive Summary

Module 15 introduces a centralized, durable, distributed-safe idempotency coordination and duplicate-request protection engine across HirrApp's financial and subscription lifecycle services. 

Financial operations (checkout initialization, payment gateway orders, webhook processing, subscription activation/cancellation, refunds, invoice generation, credit ledger debits, and add-on purchases) are guaranteed never to produce duplicate side-effects (double charges, duplicate subscriptions, unearned credit consumption, double refunds) when requests are retried due to network drops, client timeouts, accidental double submissions, or duplicate webhook deliveries.

---

## 2. Core Architectural Principles

```mermaid
flowchart TD
    Client["Client / Webhook / Service"] -->|Idempotency-Key + Payload| Filter["IdempotencyKeyValidator & Security Scope"]
    Filter --> Fingerprint["Deterministic SHA-256 Request Fingerprinting"]
    Fingerprint --> Service["IdempotencyService (Atomic Registration)"]
    Service -->|Insert / Unique Constraint| DB[("PostgreSQL: billing_idempotency_records\n(scope, idempotency_key) UNIQUE")]
    
    DB -->|New Key registered| Exec["Execute Business Action (Closure)"]
    DB -->|Hit: SUCCEEDED| Cached["Return Cached Response Immediately (No Side-Effects)"]
    DB -->|Hit: IN_PROGRESS| InProg["Reject / HTTP 409 IdempotencyInProgressException"]
    DB -->|Hit: Mismatched Fingerprint| Conflict["Reject / HTTP 409 IdempotencyConflictException"]
    DB -->|Hit: OUTCOME_UNKNOWN| Ambiguous["Reject / HTTP 409 ReconciliationRequiredException"]
    DB -->|Hit: Lease Expired| Reclaim["Reclaim Expired Worker Lease & Retry"]

    Exec -->|Success| SaveSuccess["Save Serialized Result + Status SUCCEEDED"]
    Exec -->|Transient Error| SaveRetry["Status FAILED_RETRYABLE"]
    Exec -->|Gateway Timeout / Network Drop| SaveUnknown["Status OUTCOME_UNKNOWN (Fail-Safe)"]
    Exec -->|Final Validation Error| SaveFinal["Status FAILED_FINAL"]
```

1. **Defense-in-Depth & PostgreSQL as Authority**: Redis or short-lived memory caches are auxiliary; PostgreSQL unique index `uq_billing_idempotency_scope_key (scope, idempotency_key)` is the authoritative gatekeeper. A Redis eviction or outage never permits a duplicate charge.
2. **Deterministic Fingerprinting**: Payloads are canonicalized by recursively sorting JSON object keys and omitting volatile transport fields (timestamps, tracing spans, nonces). Same key with altered financial attributes (price, plan, currency) is immediately detected as an `IdempotencyConflictException`.
3. **Fail-Closed on Ambiguity**: When an external gateway call times out or encounters network connectivity issues after submission, the system transitions to `OUTCOME_UNKNOWN` or `RECONCILIATION_REQUIRED`. It strictly refuses blind client retries until reconciliation or authorized administrative intervention.
4. **Worker Crash & Lease Recovery**: Long-running operations acquire an atomic lease (`lease_expires_at`). If a worker dies during execution, subsequent calls after lease expiration reclaim the lock rather than remaining permanently stuck.
5. **Multi-Tenant Ownership & Scope Partitioning**: Idempotency keys are explicitly scoped (e.g., `ACCOUNT:{id}`, `GLOBAL:WEBHOOK`, `USER:{id}`) ensuring tenant A cannot probe, reuse, or collide with tenant B's keys.

---

## 3. High-Level Component Topology

| Component | Class / Location | Responsibility |
| :--- | :--- | :--- |
| **Idempotency Entity** | `BillingIdempotencyEntity.java` | Durable JPA model mapped to `billing_idempotency_records` with optimistic locking (`@Version`). |
| **Repository** | `BillingIdempotencyRepository.java` | Spring Data repository providing atomic lookups, lease expirations, and status aggregate metrics. |
| **Key Validator** | `IdempotencyKeyValidator.java` | Validates key length (1..128 chars), non-emptiness, and character whitelist `^[a-zA-Z0-9_.:-]+$`. |
| **Fingerprint Service** | `IdempotencyFingerprintService.java` | Deterministic SHA-256 hash generation over canonical sorted JSON representations. |
| **Idempotency Service** | `IdempotencyServiceImpl.java` | High-level orchestration, atomic registration, cached deserialization, and admin reconciliation. |
| **Admin Controller** | `PaymentIdempotencyAdminController.java` | Super Admin operational endpoints for listing, inspection, live metrics, and resolution actions. |
| **Checkout Service** | `CheckoutOrchestrationServiceImpl.java` | Idempotent checkout session creation, preventing duplicate coupon reservations. |
| **Payment Service** | `PaymentOrchestrationServiceImpl.java` | Idempotent gateway payment order creation and payload validation. |
| **Subscription Service** | `SubscriptionLifecycleService.java` | Idempotent subscription activation, cancellation, and revocation. |
| **Billing Admin Service**| `SuperAdminBillingService.java` | Idempotent refund execution and duplicate invoice generation protection. |
| **Entitlement Service** | `EntitlementService.java` | Idempotent credit ledger debits and balance checks. |
