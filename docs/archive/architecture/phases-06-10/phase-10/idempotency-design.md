# Module 10 — Distributed Idempotency & Operation Coordination Design

## 1. Overview & Business Rationale

In a distributed microservice recruitment platform, network timeouts, gateway retries, client double-clicks, and connection drops can result in duplicate command execution. 

Executing non-idempotent business commands multiple times introduces catastrophic anomalies:
- **Double-billing or duplicated credit deductions** for subscription upgrades.
- **Multiple candidate applications** submitted for the same job vacancy.
- **Duplicate interview slots** scheduled across synchronized calendars.
- **Duplicate outbound notifications** sent to enterprise employers or applicants.

Module 10 formalizes the **Distributed Idempotency Engine**, providing database-backed deduplication, atomic claiming leases, cryptographic payload fingerprinting, and fencing token protection.

---

## 2. Relational Schema Architecture

The idempotency layer is anchored in PostgreSQL table `billing_idempotency_records`:

```sql
CREATE TABLE IF NOT EXISTS billing_idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    scope VARCHAR(128) NOT NULL,
    billing_account_id BIGINT,
    operation_type VARCHAR(64) NOT NULL,
    request_fingerprint VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    resource_id VARCHAR(128),
    response_payload TEXT,
    error_category VARCHAR(64),
    error_message VARCHAR(500),
    owner_worker_id VARCHAR(128),
    fencing_token BIGINT NOT NULL DEFAULT 1,
    last_heartbeat_at TIMESTAMP,
    provider_operation_ref VARCHAR(150),
    reconciliation_notes TEXT,
    attempt_count INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_billing_idempotency_scope_key UNIQUE (scope, idempotency_key)
);

CREATE INDEX idx_idem_scope_key ON billing_idempotency_records (scope, idempotency_key);
CREATE INDEX idx_idem_status_expires ON billing_idempotency_records (status, expires_at);
CREATE INDEX idx_idem_resource_id ON billing_idempotency_records (resource_id);
CREATE INDEX idx_idem_account_id ON billing_idempotency_records (billing_account_id);
CREATE INDEX idx_idem_created_at ON billing_idempotency_records (created_at DESC);
```

### 2.1 Multi-Tenant Scope Partitioning
The unique constraint `(scope, idempotency_key)` guarantees tenant isolation. A malicious or accidental idempotency key clash between Tenant A (`TENANT:101`) and Tenant B (`TENANT:102`) will never conflict or allow cross-tenant data leakage.

---

## 3. Idempotency State Machine & Lease Management

```mermaid
stateDiagram-v2
    [*] --> IN_PROGRESS: Atomic Insert (fencing_token = 1, lease = now + 15m)

    IN_PROGRESS --> SUCCEEDED: Business logic succeeds (Persist cached response)
    IN_PROGRESS --> FAILED_FINAL: Business logic fails permanently (e.g. 4xx / Validation)
    IN_PROGRESS --> OUTCOME_UNKNOWN: External Gateway / Downstream Timeout
    
    IN_PROGRESS --> IN_PROGRESS: Lease Expired -> Stale Recovery (Increment fencing_token)

    OUTCOME_UNKNOWN --> RECONCILIATION_REQUIRED: Discovered by Stale Recovery Job
    RECONCILIATION_REQUIRED --> SUCCEEDED: Manual or Automated Reconciliation
    RECONCILIATION_REQUIRED --> FAILED_FINAL: Reconciled as Failed

    SUCCEEDED --> [*]: Retained for 24 hours, then pruned
    FAILED_FINAL --> [*]: Retained for audit
```

### 3.1 States & Lifecycle Rules

1. `IN_PROGRESS`: Operation is currently claimed and being executed by `owner_worker_id`. Concurrent requests attempting to execute with this key receive `IdempotencyInProgressException` (HTTP 409 Conflict).
2. `SUCCEEDED`: Operation completed successfully. Subsequent requests presenting the identical key and matching payload receive the cached `response_payload` directly from the database without executing the underlying business logic.
3. `FAILED_FINAL`: The operation permanently failed (e.g., credit card declined, business rule validation violated). Subsequent identical requests are rejected immediately without retrying the failed operation.
4. `OUTCOME_UNKNOWN` / `RECONCILIATION_REQUIRED`: A downstream provider timed out or returned an ambiguous acknowledgement (e.g., payment webhook not received). Automatic retries are locked until authoritative reconciliation verifies state.

---

## 4. Cryptographic Payload Fingerprinting

### 4.1 Vulnerability: Payload Substitution Attack
A common vulnerability in naive idempotency systems occurs when a client reuses an idempotency key with different payload parameters:
- Request 1: `Idempotency-Key: key_123`, Payload: `{"planId": "STARTER", "amount": 29.00}` $\to$ Billed \$29.00.
- Request 2: `Idempotency-Key: key_123`, Payload: `{"planId": "ENTERPRISE", "amount": 999.00}` $\to$ Naive systems return cached "STARTER" response or provision Enterprise for \$29.00.

### 4.2 Canonical SHA-256 Fingerprint Implementation
HirrApp's `IdempotencyFingerprintService` prevents this vulnerability by calculating a deterministic, canonical SHA-256 hash:
1. **Field Filtering**: Volatile, non-deterministic fields (`timestamp`, `nonce`, `requestId`, `traceId`, `correlationId`, `_csrf`) are stripped.
2. **Canonical JSON Sorting**: JSON keys are sorted lexicographically at every nested level (`TreeMap`).
3. **Number Normalization**: Numerical values are stripped of trailing zeros (e.g., `10.0` $\equiv$ `10.00`).
4. **SHA-256 Hashing**: The canonicalized string is digested with SHA-256 to produce a 64-character hexadecimal hash.

```java
if (!existing.getRequestFingerprint().equals(incomingFingerprint)) {
    throw new IdempotencyConflictException(
        existing.getIdempotencyKey(),
        existing.getRequestFingerprint(),
        incomingFingerprint
    );
}
```

If the incoming fingerprint differs from the stored fingerprint, `IdempotencyConflictException` is thrown, generating HTTP 409 Conflict with an RFC 7807 error explaining the parameter mismatch.

---

## 5. Fencing Tokens & Stale Worker Neutralization

In distributed systems, a worker may experience an unannounced GC pause or network partition, causing its 15-minute lease to expire. A secondary worker reclaims the lease. If the paused zombie worker wakes up, it might attempt to write its results to the database, corrupting state.

### 5.1 Fencing Token Protocol
1. Every claim increments the integer `fencing_token`:
   $$\text{fencing\_token}_{new} = \text{fencing\_token}_{old} + 1$$
2. Database completion queries enforce a conditional optimistic lock:
   ```sql
   UPDATE billing_idempotency_records 
   SET status = 'SUCCEEDED', 
       response_payload = :response, 
       completed_at = NOW() 
   WHERE id = :id 
     AND owner_worker_id = :workerId 
     AND fencing_token = :fencingToken;
   ```
3. If the update affects 0 rows, the worker detects that its lease was revoked and discards the transaction, neutralizing stale zombie writes.

