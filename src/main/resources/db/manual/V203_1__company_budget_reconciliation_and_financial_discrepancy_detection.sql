-- ============================================================================
-- HIRRAPP REFERRAL ENGINE — MODULE 43
-- Company Budget Reconciliation & Financial Discrepancy Detection
-- Version: V203_1
-- Module Number: 43
-- Phase: 5 — Enterprise Bounty Economics & Campaign Budgets
-- ============================================================================

CREATE TABLE IF NOT EXISTS referral_budget_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    reconciliation_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT,
    reconciliation_scope VARCHAR(32) NOT NULL DEFAULT 'COMPANY_WIDE',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    records_examined INTEGER NOT NULL DEFAULT 0,
    discrepancies_detected INTEGER NOT NULL DEFAULT 0,
    discrepancies_resolved INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    initiated_by_user_id BIGINT,
    execution_trigger VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    snapshot_cutoff TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    summary_notes TEXT,
    failure_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_rbrr_reference UNIQUE (reconciliation_reference)
);

CREATE INDEX IF NOT EXISTS idx_rbrr_company_status ON referral_budget_reconciliation_runs(company_id, status);
CREATE INDEX IF NOT EXISTS idx_rbrr_campaign ON referral_budget_reconciliation_runs(campaign_id);
CREATE INDEX IF NOT EXISTS idx_rbrr_started ON referral_budget_reconciliation_runs(company_id, started_at DESC);

CREATE TABLE IF NOT EXISTS referral_budget_discrepancies (
    id BIGSERIAL PRIMARY KEY,
    discrepancy_reference VARCHAR(64) NOT NULL,
    reconciliation_run_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    financial_record_type VARCHAR(64) NOT NULL,
    financial_record_id VARCHAR(64),
    expected_amount NUMERIC(16, 2),
    observed_amount NUMERIC(16, 2),
    difference_amount NUMERIC(16, 2),
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    investigation_status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    assigned_to_user_id BIGINT,
    resolution_reason TEXT,
    resolved_by_user_id BIGINT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    detection_evidence TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_rbd_reference UNIQUE (discrepancy_reference),
    CONSTRAINT fk_rbd_run FOREIGN KEY (reconciliation_run_id) REFERENCES referral_budget_reconciliation_runs(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_rbd_run ON referral_budget_discrepancies(reconciliation_run_id);
CREATE INDEX IF NOT EXISTS idx_rbd_company_status ON referral_budget_discrepancies(company_id, investigation_status);
CREATE INDEX IF NOT EXISTS idx_rbd_campaign ON referral_budget_discrepancies(campaign_id);
CREATE INDEX IF NOT EXISTS idx_rbd_category ON referral_budget_discrepancies(category);
CREATE INDEX IF NOT EXISTS idx_rbd_severity ON referral_budget_discrepancies(severity);

CREATE TABLE IF NOT EXISTS referral_discrepancy_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    discrepancy_id BIGINT NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32),
    performed_by_user_id BIGINT,
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_rdal_discrepancy FOREIGN KEY (discrepancy_id) REFERENCES referral_budget_discrepancies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_rdal_discrepancy ON referral_discrepancy_audit_logs(discrepancy_id, created_at DESC);

-- Register Module 43 migration
INSERT INTO referral_schema_migrations (
    version_rank,
    module_number,
    version,
    description,
    applied_by,
    applied_at,
    verified_at,
    verification_hash
) VALUES (
    41,
    43,
    'V203_1',
    'Company Budget Reconciliation & Financial Discrepancy Detection',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V203_1_company_budget_reconciliation_and_financial_discrepancy_detection')
) ON CONFLICT (version) DO NOTHING;

