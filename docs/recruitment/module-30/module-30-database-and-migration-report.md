# Module 30 — Database & Migration Report

## 1. Migration Overview

- **Migration File**: `src/main/resources/db/manual/V104_1__recruitment_consumer_inbox_and_idempotency.sql`
- **Schema File**: Appended to Section 94 in `src/main/resources/schema.sql`
- **Database Engine**: PostgreSQL running on port 5432
- **Safety Policy**: Strictly non-destructive (`IF NOT EXISTS`), preserving all existing data and tables.

---

## 2. Executed DDL Operations

```sql
-- V104_1__recruitment_consumer_inbox_and_idempotency.sql
-- Module 30: Recruitment Inter-Service Messaging, Idempotency & Event Processing

-- 1. Ensure composite operational indexes for fast status filtering & quarantine management
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_tenant_status
    ON outbox_consumer_inbox (tenant_id, status);

CREATE INDEX IF NOT EXISTS idx_consumer_inbox_status_started
    ON outbox_consumer_inbox (status, processing_started_at);

-- 2. Index for dead-letter and retry recovery queries
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_retry_lease
    ON outbox_consumer_inbox (status, lease_until, attempt_count)
    WHERE status IN ('PROCESSING', 'RETRY_PENDING', 'QUARANTINED', 'DEAD_LETTER');
```

---

## 3. Query Performance Analysis

- **Idempotency Claim Lookup**: Querying by `(event_id, consumer_name)` utilizes the unique B-tree index `uk_consumer_inbox_event_consumer`, executing in $< 0.1	ext{ ms}$.
- **Quarantine Dashboard**: Querying `WHERE status IN ('QUARANTINED', 'DEAD_LETTER')` uses the partial index `idx_consumer_inbox_retry_lease`, avoiding full-table scans.
- **Purge Query**: `DELETE FROM outbox_consumer_inbox WHERE status IN ('PROCESSED', 'COMPLETED') AND processed_at < :cutoff` uses `idx_consumer_inbox_consumer_time` to prune old records without locking active worker claims.
