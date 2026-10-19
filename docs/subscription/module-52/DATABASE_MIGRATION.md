# Module 52: Database Schema & Migration Specification

## 1. Migration File: `V61_1__billing_plan_publishing_controls.sql`

```sql
-- Migration V61_1: Controlled Plan Publishing and Approval Fields
ALTER TABLE billing_plan_versions
    ADD COLUMN IF NOT EXISTS approved_by VARCHAR(100),
    ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(500),
    ADD COLUMN IF NOT EXISTS scheduled_publish_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS scheduled_job_id VARCHAR(128);

CREATE INDEX IF NOT EXISTS idx_plan_version_status_sched
    ON billing_plan_versions (status, scheduled_publish_at);
```

## 2. Table Column Schema

| Column | Type | Nullable | Description |
| :--- | :--- | :---: | :--- |
| `approved_by` | `VARCHAR(100)` | Yes | Email of the independent reviewing administrator who approved the draft. |
| `approved_at` | `TIMESTAMP` | Yes | Timestamp of approval sign-off. |
| `approval_notes` | `VARCHAR(500)` | Yes | Optional review comments or rationale. |
| `scheduled_publish_at` | `TIMESTAMP` | Yes | Timestamp for scheduled automated publication. |
| `scheduled_job_id` | `VARCHAR(128)` | Yes | Associated background job identifier if registered with job scheduler. |

## 3. Data Integrity & Concurrency

- `@Version` optimistic locking on `PlanVersionEntity` protects against concurrent conflicting draft edits or dual publication attempts.
- Composite index `idx_plan_version_status_sched` ensures O(log n) efficiency when querying overdue or due scheduled releases.
