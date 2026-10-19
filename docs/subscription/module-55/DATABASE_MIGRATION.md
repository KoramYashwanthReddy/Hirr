# HirrApp Module 55 — Database Migration & Schema Specification

---

## 1. Migration File Details

- **File Path**: `src/main/resources/db/manual/V61_4__financial_reconciliation_and_exception_queue.sql`
- **Baseline Tables Extended**:
  - `billing_reconciliation_runs` (Module 20 foundation)
  - `billing_reconciliation_discrepancies` (Module 20 foundation)

---

## 2. DDL Schema Alterations

### 2.1. `billing_reconciliation_runs` Table Extensions
```sql
ALTER TABLE billing_reconciliation_runs 
    ADD COLUMN IF NOT EXISTS run_type VARCHAR(32) NOT NULL DEFAULT 'ON_DEMAND',
    ADD COLUMN IF NOT EXISTS dry_run BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS triggered_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM',
    ADD COLUMN IF NOT EXISTS category_filter VARCHAR(64),
    ADD COLUMN IF NOT EXISTS discrepancies_unresolved INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS scan_metadata_json TEXT,
    ADD COLUMN IF NOT EXISTS duration_ms BIGINT,
    ADD COLUMN IF NOT EXISTS retry_of_run_id BIGINT;
```

### 2.2. `billing_reconciliation_discrepancies` Table Extensions
```sql
ALTER TABLE billing_reconciliation_discrepancies
    ADD COLUMN IF NOT EXISTS fingerprint VARCHAR(128),
    ADD COLUMN IF NOT EXISTS occurrence_count INT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS first_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS last_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS sla_target_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS sla_breached BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS priority VARCHAR(16) NOT NULL DEFAULT 'P3_MEDIUM',
    ADD COLUMN IF NOT EXISTS assigned_to VARCHAR(128),
    ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS triage_notes VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS suppressed_until TIMESTAMP,
    ADD COLUMN IF NOT EXISTS suppression_reason VARCHAR(500),
    ADD COLUMN IF NOT EXISTS suppressed_by VARCHAR(128),
    ADD COLUMN IF NOT EXISTS remediation_action VARCHAR(64),
    ADD COLUMN IF NOT EXISTS remediation_approval_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS remediation_approved_by VARCHAR(128),
    ADD COLUMN IF NOT EXISTS remediation_approved_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS remediation_approval_notes VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS remediation_dry_run_json TEXT,
    ADD COLUMN IF NOT EXISTS investigation_notes_json TEXT,
    ADD COLUMN IF NOT EXISTS currency VARCHAR(8),
    ADD COLUMN IF NOT EXISTS amount_discrepancy DECIMAL(19, 4),
    ADD COLUMN IF NOT EXISTS external_reference VARCHAR(128);
```

### 2.3. Performance & Lookup Indexes
```sql
CREATE INDEX IF NOT EXISTS idx_rec_disc_fingerprint ON billing_reconciliation_discrepancies(fingerprint);
CREATE INDEX IF NOT EXISTS idx_rec_disc_sla_breach ON billing_reconciliation_discrepancies(sla_breached, status);
CREATE INDEX IF NOT EXISTS idx_rec_disc_assigned_to ON billing_reconciliation_discrepancies(assigned_to, status);
CREATE INDEX IF NOT EXISTS idx_rec_disc_suppressed ON billing_reconciliation_discrepancies(suppressed_until);
CREATE INDEX IF NOT EXISTS idx_rec_runs_run_type ON billing_reconciliation_runs(run_type, status);
CREATE INDEX IF NOT EXISTS idx_rec_runs_triggered_by ON billing_reconciliation_runs(triggered_by);
```

---

## 3. Rollback Safety & Verification

All columns are added conditionally using `ADD COLUMN IF NOT EXISTS` and all indexes use `CREATE INDEX IF NOT EXISTS`. No destructive table alterations or drops are performed, guaranteeing 100% backward compatibility with Module 20 and related billing modules.
