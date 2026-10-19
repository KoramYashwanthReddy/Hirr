-- ============================================================
-- V61_4: FINANCIAL RECONCILIATION, EXCEPTION QUEUE & OPERATIONAL REPORTING ENGINE (MODULE 55)
-- ============================================================

ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS fingerprint VARCHAR(128);
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS occurrence_count INT NOT NULL DEFAULT 1;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS first_seen_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS last_seen_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS sla_target_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS sla_breached BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM';
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS suppressed_until TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS suppression_reason VARCHAR(500);
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS suppressed_by VARCHAR(128);
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_action VARCHAR(128);
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_approval_required BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_approved_by VARCHAR(128);
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_approved_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_dry_run_json TEXT;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS investigation_notes_json TEXT;
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR';
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS amount_discrepancy NUMERIC(14, 2);

CREATE INDEX IF NOT EXISTS idx_rec_disc_fingerprint ON billing_reconciliation_discrepancies (fingerprint);
CREATE INDEX IF NOT EXISTS idx_rec_disc_sla ON billing_reconciliation_discrepancies (sla_breached, sla_target_at);
CREATE INDEX IF NOT EXISTS idx_rec_disc_priority ON billing_reconciliation_discrepancies (priority);
CREATE INDEX IF NOT EXISTS idx_rec_disc_suppressed ON billing_reconciliation_discrepancies (suppressed_until);

ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS checkpoint_json TEXT;
ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS rules_executed_count INT NOT NULL DEFAULT 0;
ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS failed_checks_count INT NOT NULL DEFAULT 0;
ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS provider_available BOOLEAN NOT NULL DEFAULT TRUE;
