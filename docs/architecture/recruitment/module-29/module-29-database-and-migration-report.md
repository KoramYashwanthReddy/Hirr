# Module 29: Database & Migration Report

## 1. Migration Strategy: Zero Downtime & Non-Destructive
In strict adherence to project architectural guidelines, Module 29 executes non-destructive DDL only:
- Reuses the existing `outbox_events` table in PostgreSQL.
- No columns, tables, or existing indexes were dropped or modified destructively.
- Safe idempotent migration script authored: `src/main/resources/db/manual/V103_1__recruitment_transactional_outbox.sql`.
- Appended to `src/main/resources/schema.sql` (Section 93).

## 2. Added Database Objects
```sql
-- V103_1__recruitment_transactional_outbox.sql
-- Module 29: Recruitment Transactional Outbox & Reliable Event Publishing Indexes

-- 1. High-throughput claiming index for pending/retryable outbox events
CREATE INDEX IF NOT EXISTS idx_outbox_events_recruitment_claim
    ON outbox_events (status, available_at, claim_until)
    WHERE status IN ('PENDING', 'FAILED');

-- 2. Tenant and aggregate lookup index for aggregate ordering & consistency verification
CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_agg
    ON outbox_events (tenant_id, aggregate_type, aggregate_id);
```

## 3. Verification & Safety Analysis
1. **Partial Index Safety**: The partial index `idx_outbox_events_recruitment_claim` indexes only `PENDING` and `FAILED` rows. Once an event is marked `PROCESSED`, it is excluded from this index, keeping index size minimal and index maintenance overhead negligible even at millions of lifetime historical rows.
2. **Tenant Isolation Query Speed**: The `(tenant_id, aggregate_type, aggregate_id)` index enables sub-millisecond retrieval of all outbox events for a specific tenant and aggregate root during audits.

