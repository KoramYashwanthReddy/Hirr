# HirrApp Module 37: Database Migration Specification
## Section 77: Distributed Idempotency & Operation Coordination Engine

---

## 1. Migration Overview

Module 37 enhances the durable operation storage in PostgreSQL (`billing_idempotency_records`) to support distributed lease ownership, fencing tokens, heartbeats, provider references, and reconciliation notes.

All statements conform to the repository conventions:
- Delimited by `^^^` (`spring.sql.init.separator: ^^^`).
- Fully idempotent using `ADD COLUMN IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS`.
- Zero downtime; non-blocking column additions.

---

## 2. SQL Migration Script (Section 77 in `schema.sql`)

```sql
-- ============================================================
-- 77. DISTRIBUTED IDEMPOTENCY & OPERATION COORDINATION ENGINE (MODULE 37)
-- ============================================================

-- 77.1 Distributed Operation Coordination Columns on billing_idempotency_records
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS owner_worker_id VARCHAR(128)^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS fencing_token BIGINT NOT NULL DEFAULT 1^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS last_heartbeat_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS provider_operation_ref VARCHAR(150)^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS reconciliation_notes TEXT^^^

-- 77.2 Distributed Coordination & Recovery Indexes
CREATE INDEX IF NOT EXISTS idx_idem_recovery_scan ON billing_idempotency_records (status, expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_idem_provider_ref ON billing_idempotency_records (provider_operation_ref)^^^
CREATE INDEX IF NOT EXISTS idx_idem_owner_fencing ON billing_idempotency_records (owner_worker_id, fencing_token)^^^
CREATE INDEX IF NOT EXISTS idx_idem_op_type_status ON billing_idempotency_records (operation_type, status)^^^
```

---

## 3. Schema Dictionary & Constraints

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `owner_worker_id` | VARCHAR(128) | NULL | Identifier of the worker node or thread currently executing the operation attempt. |
| `fencing_token` | BIGINT | NOT NULL DEFAULT 1 | Monotonically incrementing token used to prevent stale worker writes. |
| `last_heartbeat_at` | TIMESTAMP | NULL | Timestamp of last heartbeat lease extension from the active worker. |
| `provider_operation_ref` | VARCHAR(150) | NULL | External provider reference (e.g. `pay_rzp_...`, `ch_stripe_...`) for reconciliation. |
| `reconciliation_notes` | TEXT | NULL | Administrative resolution audit notes and explanation. |

---

## 4. Index Optimization

1. `idx_idem_recovery_scan (status, expires_at)`:
   Enables index-only scans for background daemon lease expiration sweeps (`findStaleProcessingLeases`).
2. `idx_idem_provider_ref (provider_operation_ref)`:
   Facilitates sub-millisecond lookup when processing asynchronous webhook settlement callbacks.
3. `idx_idem_owner_fencing (owner_worker_id, fencing_token)`:
   Optimizes atomic fenced updates and heartbeats.
4. `idx_idem_op_type_status (operation_type, status)`:
   Accelerates admin monitoring and live dashboard KPI aggregations.
