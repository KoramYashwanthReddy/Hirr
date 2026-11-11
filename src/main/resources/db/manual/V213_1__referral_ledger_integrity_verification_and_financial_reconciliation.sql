-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 53: Ledger Integrity Verification & End-to-End Financial Reconciliation
-- Script: V213_1__referral_ledger_integrity_verification_and_financial_reconciliation.sql
-- =============================================================================

-- 1. REFERRAL LEDGER RECONCILIATION RUNS
CREATE TABLE IF NOT EXISTS referral_ledger_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_reference VARCHAR(64) NOT NULL,
    reconciliation_type VARCHAR(40) NOT NULL DEFAULT 'FULL_END_TO_END',
    scope VARCHAR(32) NOT NULL DEFAULT 'COMPANY_SPECIFIC',
    company_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    records_examined INTEGER NOT NULL DEFAULT 0,
    discrepancies_detected INTEGER NOT NULL DEFAULT 0,
    checks_passed INTEGER NOT NULL DEFAULT 0,
    checks_failed INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    initiated_by_user_id BIGINT,
    trigger_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    period_start TIMESTAMP WITHOUT TIME ZONE,
    period_end TIMESTAMP WITHOUT TIME ZONE,
    summary_notes TEXT,
    failure_reason TEXT,
    idempotency_key VARCHAR(128) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_ledger_rec_run_ref UNIQUE (run_reference),
    CONSTRAINT uk_ref_ledger_rec_run_idem UNIQUE (idempotency_key),
    CONSTRAINT chk_ref_ledger_rec_run_status CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED')),
    CONSTRAINT chk_ref_ledger_rec_run_type CHECK (reconciliation_type IN (
        'FULL_END_TO_END',
        'LEDGER_INTEGRITY_ONLY',
        'OPERATIONAL_RECONCILIATION_ONLY',
        'TRIAL_BALANCE_ONLY'
    )),
    CONSTRAINT chk_ref_ledger_rec_run_scope CHECK (scope IN ('GLOBAL', 'COMPANY_SPECIFIC'))
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_rec_run_comp ON referral_ledger_reconciliation_runs(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_rec_run_status ON referral_ledger_reconciliation_runs(status);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_rec_run_started ON referral_ledger_reconciliation_runs(started_at DESC);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_rec_run_created ON referral_ledger_reconciliation_runs(created_at);

-- 2. REFERRAL LEDGER DISCREPANCIES
CREATE TABLE IF NOT EXISTS referral_ledger_discrepancies (
    id BIGSERIAL PRIMARY KEY,
    discrepancy_reference VARCHAR(64) NOT NULL,
    fingerprint VARCHAR(255) NOT NULL,
    reconciliation_run_id BIGINT NOT NULL REFERENCES referral_ledger_reconciliation_runs(id) ON DELETE CASCADE,
    company_id BIGINT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    financial_record_type VARCHAR(64) NOT NULL,
    financial_record_id VARCHAR(128) NOT NULL,
    expected_condition TEXT NOT NULL,
    observed_condition TEXT NOT NULL,
    discrepancy_amount NUMERIC(18, 4),
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'NEWLY_DETECTED',
    resolution_reference VARCHAR(128),
    investigation_notes TEXT,
    first_detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    last_detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_ledger_disc_ref UNIQUE (discrepancy_reference),
    CONSTRAINT chk_ref_ledger_disc_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_ref_ledger_disc_status CHECK (status IN (
        'NEWLY_DETECTED',
        'UNDER_INVESTIGATION',
        'CONFIRMED_DISCREPANCY',
        'RESOLVED',
        'VALID_EXCEPTION'
    )),
    CONSTRAINT chk_ref_ledger_disc_category CHECK (category IN (
        'JOURNAL_IMBALANCE',
        'DUPLICATE_POSTING',
        'MISSING_REQUIRED_JOURNAL',
        'ORPHANED_JOURNAL_REFERENCE',
        'INVALID_ACCOUNT_ASSOCIATION',
        'CURRENCY_MISMATCH',
        'AMOUNT_MISMATCH',
        'ESCROW_PAYABLE_INCONSISTENCY',
        'INVALID_COMPENSATING_TRANSACTION',
        'TRIAL_BALANCE_IMBALANCE',
        'BUDGET_LEDGER_MISMATCH',
        'SUSPECTED_IMMUTABLE_ALTERATION'
    ))
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_disc_run ON referral_ledger_discrepancies(reconciliation_run_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_disc_fingerprint ON referral_ledger_discrepancies(fingerprint);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_disc_comp_status ON referral_ledger_discrepancies(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_disc_cat ON referral_ledger_discrepancies(category);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_disc_sev ON referral_ledger_discrepancies(severity);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_disc_created ON referral_ledger_discrepancies(created_at);

-- 3. REFERRAL LEDGER DISCREPANCY AUDIT LOGS
CREATE TABLE IF NOT EXISTS referral_ledger_discrepancy_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    discrepancy_id BIGINT NOT NULL REFERENCES referral_ledger_discrepancies(id) ON DELETE CASCADE,
    action VARCHAR(64) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32),
    performed_by_user_id BIGINT,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_disc_audit ON referral_ledger_discrepancy_audit_logs(discrepancy_id, created_at DESC);

-- 4. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    51,
    53,
    'V213_1',
    'Referral Ledger Integrity Verification and End-to-End Financial Reconciliation',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V213_1_referral_ledger_integrity_verification_and_financial_reconciliation')
) ON CONFLICT (version) DO NOTHING;

