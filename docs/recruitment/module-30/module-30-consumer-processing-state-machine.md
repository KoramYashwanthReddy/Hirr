# Module 30 — Consumer Processing State Machine

## 1. State Machine Definition

The consumer inbox tracks the precise state of every incoming event throughout its lifecycle. The lifecycle states are defined in `ConsumerInboxStatus`:

```mermaid
stateDiagram-v2
    [*] --> RECEIVED: Ingested from Transport
    RECEIVED --> PROCESSING: Claim Acquired (Lease Active)
    
    PROCESSING --> PROCESSED: Business Mutation & Commit Succeeded
    PROCESSED --> COMPLETED: Alias Terminal Success
    
    PROCESSING --> RETRY_PENDING: Transient Error (Attempt < Max)
    RETRY_PENDING --> PROCESSING: Re-claimed after Backoff Window
    
    PROCESSING --> DEAD_LETTER: Transient Error (Attempt >= Max)
    PROCESSING --> QUARANTINED: Poison Pill / Permanent Error
    
    DEAD_LETTER --> RETRY_PENDING: Operator Replay Triggered
    QUARANTINED --> RETRY_PENDING: Operator Replay Triggered
    
    PROCESSED --> [*]: Purged after Retention Window (30 Days)
    COMPLETED --> [*]: Purged after Retention Window (30 Days)
```

---

## 2. State Invariants & Definitions

| State | Category | Description | Terminal? | Replayable? |
| :--- | :--- | :--- | :--- | :--- |
| `RECEIVED` | Initial | Event received from transport; awaiting worker claim. | No | N/A |
| `PROCESSING` | Active | Actively claimed by a worker instance under an active lease (`lease_until > now`). | No | No (Active lease) |
| `PROCESSED` | Success | Successfully executed and committed atomically to the database. | Yes | No (Suppressed) |
| `COMPLETED` | Success | Canonical alias for `PROCESSED` under Module 30 specification. | Yes | No (Suppressed) |
| `RETRY_PENDING` | Recoverable | Transient failure occurred; eligible for re-claiming once backoff expires. | No | Automatic |
| `DEAD_LETTER` | Failure | Transient retry budget exhausted (exceeded max retries). | Yes | Yes (Via Operator) |
| `QUARANTINED` | Failure | Non-retryable poison pill or permanent validation error isolated with diagnostics. | Yes | Yes (Via Operator) |
| `FAILED_PERMANENTLY`| Failure | Terminal business policy failure. | Yes | Yes (Via Operator) |

---

## 3. Terminal State Enforcement

Methods `ConsumerInboxStatus.isTerminal()` and `ConsumerInboxStatus.isSuccessful()` provide formal contract verification:
- Terminal success states (`PROCESSED`, `COMPLETED`) can NEVER transition back to active processing unless explicitly reset by authorized administrative tools.
- Terminal failure states (`DEAD_LETTER`, `QUARANTINED`) prevent repeated automatic retries from flooding downstream microservices.
