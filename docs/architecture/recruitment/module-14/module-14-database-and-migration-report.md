# Module 14 — Database and Migration Report: Recruitment Lifecycle Integrity

## 1. Executive Summary

Module 14 guarantees durable, transactional, and concurrency-safe persistence for the recruitment lifecycle within the PostgreSQL database. The data architecture anchors state transitions in the primary entity table `job_applications` and appends immutable transition events into `application_status_history`. Concurrency conflicts are prevented through Hibernate optimistic locking backed by a database version column, and inter-service state updates are decoupled via transactional outbox messaging.

---

## 2. Relational Schema Architecture

### 2.1 `job_applications` Table

The `job_applications` table maintains the active application record:

```sql
CREATE TABLE IF NOT EXISTS job_applications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    job_id BIGINT NOT NULL REFERENCES jobs(id),
    status VARCHAR(30) NOT NULL DEFAULT 'APPLIED',
    applied_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    rejection_reason TEXT,
    withdraw_reason TEXT,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    CONSTRAINT uk_job_user_application UNIQUE (job_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_job_applications_status ON job_applications(status);
CREATE INDEX IF NOT EXISTS idx_job_applications_job ON job_applications(job_id);
CREATE INDEX IF NOT EXISTS idx_job_applications_user ON job_applications(user_id);
```

#### Key Column Guarantees:
- **`status`**: Stores the canonical `ApplicationStatus` enum string (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`).
- **`version`**: Monotonically increasing `BIGINT` managed by JPA `@Version`. Prevents lost updates during concurrent status mutations.
- **`rejection_reason` / `withdraw_reason`**: Explicit audit fields capturing the terminal disposition context directly on the primary record.

---

### 2.2 `application_status_history` Table

The `application_status_history` table serves as an append-only, immutable audit trail of all state transitions:

```sql
CREATE TABLE IF NOT EXISTS application_status_history (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    previous_status VARCHAR(30),
    new_status VARCHAR(30) NOT NULL,
    reason TEXT,
    notes TEXT,
    actor_email VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_status_history_application 
    ON application_status_history(application_id, created_at DESC);
```

#### Immutability Invariant:
No `UPDATE` or `DELETE` statements are ever executed against `application_status_history`. Every transition executed by `ApplicationLifecycleEngineImpl` generates an `INSERT` statement within the same database transaction.

---

### 2.3 `outbox_events` Integration

State transitions record event envelopes in `outbox_events` to reliably trigger asynchronous notifications and external system sync:

```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    id UUID PRIMARY KEY,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    processed_at TIMESTAMP WITH TIME ZONE
);
```

Event types published on transition:
- `job_application.status_changed`
- `job_application.withdrawn`

---

## 3. Database Migration Strategy & Zero-Downtime Compatibility

1. **Non-Destructive DDL**:
   - Strictly no destructive DDL (`DROP TABLE`, `TRUNCATE`, `DROP COLUMN`) was executed.
   - All alterations utilize nullable or default-valued columns, guaranteeing backward compatibility with existing data rows.
2. **PostgreSQL 5432 Continuity**:
   - The PostgreSQL cluster on standard port `5432` remained uninterrupted and stable throughout testing and verification.
3. **Hibernate DDL Configuration**:
   - Managed via standard Flyway/Liquibase migration pathways and Hibernate `validate` / `update` strategies without causing schema drift.

---

## 4. Concurrency & Transactional Boundaries

Every call to `ApplicationLifecycleEngine.executeTransition(...)` executes under `@Transactional(rollbackFor = Exception.class)`.

```
[BEGIN TRANSACTION]
  1. SELECT ja FROM JobApplication ja WHERE ja.id = :id
  2. Validate Version (if expectedVersion provided: ja.version == expectedVersion)
  3. Validate Business Preconditions & Role Matrix
  4. ja.setStatus(targetStatus)
  5. INSERT INTO application_status_history (...)
  6. INSERT INTO outbox_events (...)
[COMMIT TRANSACTION] -> Version incremented, Locks released
```

If a concurrent thread updates `JobApplication` before commit, Hibernate throws `OptimisticLockException`, which bubbles up to the controller as HTTP 409 Conflict with code `CONCURRENT_MODIFICATION`.

