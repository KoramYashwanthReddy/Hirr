# HirrApp Module 37: Distributed Idempotency & Operation Coordination Engine
## Architectural Specification & Distributed System Design

---

## 1. Executive Summary

Module 37 establishes an enterprise-grade, distributed idempotency and operation-coordination layer across all financial, subscription, billing, webhook, invoice, refund, renewal, entitlement, seat, usage, and background-processing systems within HirrApp.

In a modern cloud deployment with multiple concurrent application nodes, asynchronous background workers, payment gateway callbacks, webhook deliveries, and network retries, standard database isolation is necessary but insufficient to coordinate logical business actions across network boundaries.

Module 37 implements **durable operation identity**, **canonical request fingerprinting**, **atomic concurrency-safe operation claiming**, **optimistic worker ownership with fencing tokens**, **safe result replay**, and **automated background recovery of abandoned leases**.

---

## 2. Core Architectural Principles

1. **One Logical Business Effect per Intended Operation:**
   The fundamental invariant is preventing duplicated real-world effects (such as double charges, duplicate invoice numbers, repeated subscription renewals, or double-refunded credits) under arbitrary retries or race conditions.

2. **Durable Database-Authoritative State:**
   In-memory locks and distributed Redis caches are transient optimizations. Durable correctness and idempotency evidence reside authoritatively in PostgreSQL via `billing_idempotency_records` with composite uniqueness constraints and fencing tokens.

3. **No Unfenced Worker Overwrites:**
   When a long-running worker stalls or crashes and its lease expires, a recovering worker claims ownership and increments a monotonic `fencing_token`. Any subsequent completion or heartbeat attempt from the original stale worker is rejected with `StaleWorkerFencingException`.

4. **Ambiguity Requires Authoritative Reconciliation:**
   When external payment providers (e.g. Razorpay, Stripe) or downstream services time out, the system never assumes failure or blindly issues a duplicate charge. The operation enters `WAITING_FOR_EXTERNAL_RESULT` or `RECONCILIATION_REQUIRED` until authoritative confirmation is established.

5. **Tenant Isolation by Construction:**
   All idempotency scopes are prefixed by tenant context (`ACCOUNT:<billingAccountId>`) or explicitly designated as `GLOBAL`. Clients cannot probe, replay, or infer operational results across tenant boundaries.

---

## 3. High-Level Architecture Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Client as API Client / Worker
    participant GW as API Gateway / Controller
    participant Engine as Idempotency Coordination Engine
    participant DB as PostgreSQL (billing_idempotency_records)
    participant Provider as Payment Gateway / Downstream

    Client->>GW: POST /checkout (Idempotency-Key: X)
    GW->>Engine: execute(key, scope, accountId, type, payload)
    Engine->>Engine: Calculate SHA-256 Fingerprint
    Engine->>DB: Atomically Claim Operation (claimOperation)
    alt Record Exists & Status == SUCCEEDED
        DB-->>Engine: Cached Response Payload
        Engine-->>GW: Safe Replay (HTTP 200/201)
        GW-->>Client: Cached Response
    else Record Exists & Status == IN_PROGRESS (Lease Active)
        Engine-->>GW: IdempotencyInProgressException (HTTP 409)
        GW-->>Client: 409 Conflict / In-Progress
    else Record Exists & Fingerprint Mismatch
        Engine-->>GW: IdempotencyConflictException (HTTP 409)
        GW-->>Client: 409 Conflict: Parameter Tampering Detected
    else New Record Claimed (fencing_token = 1, status = IN_PROGRESS)
        Engine->>Provider: Execute External Call
        alt Success
            Engine->>DB: completeWithFencing(token=1, status=SUCCEEDED)
            DB-->>Engine: 1 row updated
            Engine-->>Client: Fresh Operation Result
        alt Network / Gateway Timeout
            Engine->>DB: failOperation(status=OUTCOME_UNKNOWN)
            DB-->>Engine: Stored ambiguous status
            Engine-->>Client: Gateway Timeout (Requires Reconciliation)
        end
    end
```

---

## 4. Key Component Responsibilities

| Component | Responsibility |
| :--- | :--- |
| `BillingIdempotencyEntity` | JPA Entity modeling durable operation state, request fingerprint, leases, worker identity, and fencing tokens. |
| `BillingIdempotencyRepository` | PostgreSQL data access with atomic lease claiming, heartbeats, and fencing queries. |
| `IdempotencyFingerprintService` | Normalizes request payloads and computes deterministic SHA-256 digests. |
| `IdempotencyKeyValidator` | Enforces format rules, length limits (1-128 chars), and allowed charset. |
| `IdempotencyService` / `Impl` | Core orchestration logic: atomic claim, lease extension, fencing verification, execution, and replay. |
| `DistributedOperationRecoveryScheduler` | Periodic background daemon scanning for expired leases, rescheduling retryable tasks, and escalating ambiguous outcomes. |
| `OperationStatusController` | Tenant-isolated operational query endpoint (`GET /api/v1/operations/{operationId}`). |
| `PaymentIdempotencyAdminController` | Super Admin operational interface for monitoring, statistics, recovery, and manual reconciliation. |
