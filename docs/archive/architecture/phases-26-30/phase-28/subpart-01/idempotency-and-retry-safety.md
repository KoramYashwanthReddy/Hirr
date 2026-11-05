# Module 28 — Idempotency and Retry Safety

## 1. Overview

In distributed architectures, network timeouts, client retries, and gateway reconnections frequently produce duplicate HTTP requests. If a quota reservation or commitment is executed multiple times due to a client retry, companies could suffer from premature quota exhaustion and false overage billing.

Module 28 implements end-to-end idempotency protection using authoritative idempotency records stored in PostgreSQL (`recruitment_idempotency_records`).

---

## 2. Idempotency Key Scoping & Semantic Identity

An idempotency token is uniquely scoped to three dimensions:
$$\text{Scope} = (\text{company\_id}, \text{idempotency\_key}, \text{operation})$$

This tuple is enforced by a PostgreSQL unique constraint:
```sql
CONSTRAINT uk_recruitment_idempotency UNIQUE (company_id, idempotency_key, operation)
```

### Supported Operations:
- `RESERVE`: Idempotent pre-flight reservation requests.
- `COMMIT`: Idempotent post-flight commit requests.
- `RELEASE`: Idempotent cancellation requests.

---

## 3. Payload Fingerprinting (SHA-256 Request Hash)

To prevent key collision and semantic misuse (e.g. attempting to execute two entirely different operations with the same `Idempotency-Key` header), Module 28 computes a SHA-256 hash of the critical request attributes:
$$\text{Hash} = \text{SHA-256}\left(\text{company\_id} + \text{":"} + \text{feature\_key} + \text{":"} + \text{quantity}\right)$$

### Execution Flow:
1. When a request arrives with an `idempotencyKey`:
   - Checks if an existing record matches `(company_id, idempotency_key, operation)`.
2. **If Record Exists:**
   - Compares the incoming request SHA-256 hash against `record.request_hash`.
   - **Hash Mismatch:** Rejects the request with **HTTP 409 Conflict** (`IdempotencyConflictException`):
     ```json
     {
       "error": "Conflict",
       "message": "Idempotency key was previously used with different parameters"
     }
     ```
   - **Hash Match:** Deserializes the previously persisted `response_body` and returns it directly to the caller with the original HTTP status code. No database locks are acquired, and no counters are updated.
3. **If Record Does Not Exist:**
   - Executes the core reservation/commit logic.
   - Serializes the result to JSON and stores the idempotency record.

---

## 4. Replay Verification Guarantees

| Scenario | Behavior | Quota Impact | Ledger Impact | HTTP Response |
| :--- | :--- | :--- | :--- | :--- |
| **First Request** | Executes reservation | Capacity reserved | N/A | `201 Created` |
| **Identical Replay** | Returns cached result | Zero change | Zero change | `200 OK` / `201 Created` |
| **Tampered Replay** | Detects hash mismatch | Zero change | Zero change | `409 Conflict` |
| **Commit Replay** | Checks reservation state | Zero change | Zero duplicate entry | `200 OK` |

