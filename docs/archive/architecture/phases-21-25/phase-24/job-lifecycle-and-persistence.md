# Module 24 — Job Domain Model, Lifecycle, and Persistence

## 1. Domain Entities and Schema

The scheduling subsystem is backed by two primary tables created via Flyway migration `V8__module24_background_jobs_and_scheduling.sql`:

1. `scheduled_jobs`: Primary job state store with lease metadata, fencing tokens, and failure classifications.
2. `scheduled_job_executions`: Immutable audit trail recording every worker execution attempt and outcome.

```sql
CREATE TABLE scheduled_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_key VARCHAR(64) NOT NULL UNIQUE,
    job_type VARCHAR(64) NOT NULL,
    tenant_id BIGINT,
    recipient_id BIGINT NOT NULL,
    recipient_email VARCHAR(255),
    business_entity_id VARCHAR(128),
    business_entity_type VARCHAR(64),
    scheduled_time TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_attempt_time TIMESTAMP WITH TIME ZONE,
    lease_owner VARCHAR(128),
    lease_expires_at TIMESTAMP WITH TIME ZONE,
    fencing_token BIGINT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(150) UNIQUE,
    correlation_id VARCHAR(64),
    payload VARCHAR(2048),
    last_error VARCHAR(1000),
    last_error_category VARCHAR(64),
    escalated BOOLEAN NOT NULL DEFAULT FALSE,
    escalation_level INT NOT NULL DEFAULT 0,
    escalated_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    cancelled_by VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
```

---

## 2. Job Lifecycle State Transitions

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED: scheduleJob (idempotency checked)
    SCHEDULED --> RUNNING: Atomic Claim (fencing_token + 1)
    RETRY_WAIT --> RUNNING: Atomic Claim (next_attempt_time <= now)
    
    RUNNING --> COMPLETED: Success (fencingToken verified)
    RUNNING --> RETRY_WAIT: Transient Failure (attempt < maxAttempts)
    RUNNING --> FAILED: Permanent Failure or Max Attempts Exceeded
    RUNNING --> EXPIRED: Suppressed / Consent Revoked / Event Cancelled
    
    SCHEDULED --> CANCELLED: cancelJob / cancelByEntity
    RETRY_WAIT --> CANCELLED: cancelJob / cancelByEntity
    RUNNING --> CANCELLED: Explicit cancellation
    
    RUNNING --> RETRY_WAIT: Stale Recovery (lease expired, attempt < max)
    RUNNING --> FAILED: Stale Recovery (lease expired, attempt >= max)
    FAILED --> RETRY_WAIT: Authorized Admin Manual Retry
    
    COMPLETED --> [*]
    CANCELLED --> [*]
    EXPIRED --> [*]
```

### Invalid State Transitions Prevented:
- Completing a cancelled or expired job.
- Finalizing a job when `fencing_token` does not match the claim token.
- Rescheduling a completed or cancelled job.
- Indefinitely retrying permanent validation errors or suppressed recipients.

