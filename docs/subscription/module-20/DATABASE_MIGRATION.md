# Module 20 — Database Schema & Migration Specification

## 1. Schema Additions in `src/main/resources/schema.sql` (Section 60)

```sql
-- =========================================================================
-- SECTION 60: MODULE 20 - SUBSCRIPTION RECONCILIATION & LIFECYCLE RECOVERY
-- =========================================================================

CREATE TABLE IF NOT EXISTS billing_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_ref VARCHAR(100) NOT NULL,
    run_type VARCHAR(50) NOT NULL DEFAULT 'SCHEDULED',
    scope VARCHAR(50) NOT NULL DEFAULT 'GLOBAL',
    target_id BIGINT,
    is_dry_run BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(50) NOT NULL DEFAULT 'RUNNING',
    scanned_records_count INTEGER NOT NULL DEFAULT 0,
    discrepancies_detected_count INTEGER NOT NULL DEFAULT 0,
    discrepancies_repaired_count INTEGER NOT NULL DEFAULT 0,
    discrepancies_unresolved_count INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    executed_by VARCHAR(150),
    error_summary TEXT,
    summary_json TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_rec_run_ref UNIQUE (run_ref)
);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_run_status ON billing_reconciliation_runs(status, created_at DESC);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_run_type ON billing_reconciliation_runs(run_type, created_at DESC);
^^^

CREATE TABLE IF NOT EXISTS billing_reconciliation_discrepancies (
    id BIGSERIAL PRIMARY KEY,
    discrepancy_ref VARCHAR(100) NOT NULL,
    run_id BIGINT REFERENCES billing_reconciliation_runs(id) ON DELETE SET NULL,
    category VARCHAR(60) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    entity_type VARCHAR(60) NOT NULL,
    entity_id BIGINT NOT NULL,
    billing_account_id BIGINT,
    detection_rule VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'DETECTED',
    auto_repair_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    repair_attempt_count INTEGER NOT NULL DEFAULT 0,
    last_repair_at TIMESTAMP WITHOUT TIME ZONE,
    last_repair_outcome VARCHAR(100),
    last_repair_error TEXT,
    evidence_summary VARCHAR(500),
    evidence_details TEXT,
    recommended_action VARCHAR(255),
    assigned_reviewer VARCHAR(150),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by VARCHAR(150),
    resolution_notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_rec_disc_ref UNIQUE (discrepancy_ref)
);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_status_sev ON billing_reconciliation_discrepancies(status, severity);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_category_status ON billing_reconciliation_discrepancies(category, status);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_entity ON billing_reconciliation_discrepancies(entity_type, entity_id);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_run_id ON billing_reconciliation_discrepancies(run_id);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_account ON billing_reconciliation_discrepancies(billing_account_id);
^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_created_at ON billing_reconciliation_discrepancies(created_at DESC);
^^^
```

## 2. Integrity and Concurrency Controls

* **`uq_rec_run_ref`**: Ensures idempotency of reconciliation run reference tracking.
* **`uq_rec_disc_ref`**: Protects discrepancy instances with unique audit identifiers.
* **Optimistic Locking (`@Version`)**: Protects both `billing_reconciliation_runs` and `billing_reconciliation_discrepancies` against lost updates during concurrent worker execution.
* **High-Performance Indexes**: Composite indexes optimize queries for open discrepancies by category/severity, active runs, and entity lookups.
