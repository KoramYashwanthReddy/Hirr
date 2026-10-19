# HirrApp Module 43: Database Migration Specification

## 1. Schema Changes (Section 83 in `schema.sql`)

The database migration for Module 43 extends the existing `billing_audit_logs` table and introduces the dedicated `billing_audit_integrity_runs` table for auditing verification operations.

```sql
-- ==============================================================================
-- SECTION 83: MODULE 43 - BILLING AUDIT TRAIL & ADMINISTRATIVE ACCOUNTABILITY ENGINE
-- ==============================================================================

-- 1. Extend billing_audit_logs with cryptographic hash chaining and categorization
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS event_category VARCHAR(50);
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS actor_type VARCHAR(50);
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS diff_json TEXT;
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS partition_key VARCHAR(100);
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS chain_sequence BIGINT;
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS previous_hash VARCHAR(64);
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS integrity_hash VARCHAR(64);

-- 2. Audit Verification Runs Table
CREATE TABLE IF NOT EXISTS billing_audit_integrity_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL UNIQUE,
    verifier_email VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL,
    total_records_checked INT NOT NULL,
    violations_detected INT NOT NULL,
    details_json TEXT,
    started_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP NOT NULL
);

-- 3. High-Performance Operational Indexes
CREATE INDEX IF NOT EXISTS idx_audit_log_event_id ON billing_audit_logs(event_id);
CREATE INDEX IF NOT EXISTS idx_audit_log_tenant_created ON billing_audit_logs(billing_account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_log_action_created ON billing_audit_logs(action, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_log_category_created ON billing_audit_logs(event_category, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_log_actor_email ON billing_audit_logs(actor_email);
CREATE INDEX IF NOT EXISTS idx_audit_log_target_resource ON billing_audit_logs(target_entity, target_entity_id);
CREATE INDEX IF NOT EXISTS idx_audit_log_partition_seq ON billing_audit_logs(partition_key, chain_sequence);
CREATE INDEX IF NOT EXISTS idx_audit_integrity_run_id ON billing_audit_integrity_runs(run_id);
CREATE INDEX IF NOT EXISTS idx_audit_integrity_status ON billing_audit_integrity_runs(status);
```

---

## 2. Index Justifications

| Index | Access Pattern |
|---|---|
| `idx_audit_log_event_id` | Fast exact lookup for individual audit events (`GET /audit/{eventId}`) |
| `idx_audit_log_tenant_created` | Tenant-scoped history queries ordered by most recent entries (`GET /account/{id}/audit-trail`) |
| `idx_audit_log_category_created` | Super Admin dashboard category filtering |
| `idx_audit_log_target_resource` | Resource history timeline (`GET /resources/{resourceType}/{resourceId}`) |
| `idx_audit_log_partition_seq` | Partitioned hash chain verification ordered sequentially |
| `idx_audit_integrity_run_id` | Quick lookup of verification run details |
