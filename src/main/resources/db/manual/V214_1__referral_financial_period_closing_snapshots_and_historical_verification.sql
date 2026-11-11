-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 54: Financial Period Closing, Ledger Snapshots & Historical Balance Verification
-- Script: V214_1__referral_financial_period_closing_snapshots_and_historical_verification.sql
-- =============================================================================

-- 1. REFERRAL FINANCIAL PERIODS
CREATE TABLE IF NOT EXISTS referral_financial_periods (
    id BIGSERIAL PRIMARY KEY,
    period_reference VARCHAR(64) NOT NULL,
    company_id BIGINT,
    period_name VARCHAR(128) NOT NULL,
    period_type VARCHAR(32) NOT NULL DEFAULT 'MONTHLY',
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    closed_at TIMESTAMP WITHOUT TIME ZONE,
    closed_by_user_id BIGINT,
    reopened_at TIMESTAMP WITHOUT TIME ZONE,
    reopened_by_user_id BIGINT,
    reopen_reason TEXT,
    closing_reconciliation_run_id BIGINT,
    latest_snapshot_id BIGINT,
    latest_snapshot_version INTEGER NOT NULL DEFAULT 0,
    closing_notes TEXT,
    failure_reason TEXT,
    idempotency_key VARCHAR(128) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_fin_period_ref UNIQUE (period_reference),
    CONSTRAINT uk_ref_fin_period_idem UNIQUE (idempotency_key),
    CONSTRAINT chk_ref_fin_period_dates CHECK (period_start < period_end),
    CONSTRAINT chk_ref_fin_period_type CHECK (period_type IN ('MONTHLY', 'QUARTERLY', 'ANNUAL', 'CUSTOM')),
    CONSTRAINT chk_ref_fin_period_status CHECK (status IN ('OPEN', 'CLOSING', 'CLOSED', 'CLOSE_FAILED', 'REOPENED'))
);

CREATE INDEX IF NOT EXISTS idx_ref_fin_period_comp_status ON referral_financial_periods(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_fin_period_dates ON referral_financial_periods(company_id, currency, period_start, period_end);
CREATE INDEX IF NOT EXISTS idx_ref_fin_period_created ON referral_financial_periods(created_at DESC);

-- 2. REFERRAL LEDGER PERIOD SNAPSHOTS (IMMUTABLE HEADER SNAPSHOTS)
CREATE TABLE IF NOT EXISTS referral_ledger_period_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_reference VARCHAR(64) NOT NULL,
    financial_period_id BIGINT NOT NULL REFERENCES referral_financial_periods(id) ON DELETE RESTRICT,
    company_id BIGINT,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    snapshot_version INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'FINALIZED',
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    opening_total_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    opening_total_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    period_total_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    period_total_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    closing_total_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    closing_total_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    journal_count INTEGER NOT NULL DEFAULT 0,
    entry_count INTEGER NOT NULL DEFAULT 0,
    active_escrow_balance NUMERIC(18, 4) NOT NULL DEFAULT 0,
    pending_payable_balance NUMERIC(18, 4) NOT NULL DEFAULT 0,
    compensated_amount_total NUMERIC(18, 4) NOT NULL DEFAULT 0,
    reconciliation_run_id BIGINT,
    integrity_hash VARCHAR(128) NOT NULL,
    created_by_user_id BIGINT,
    finalized_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_ledger_per_snap_ref UNIQUE (snapshot_reference),
    CONSTRAINT uk_ref_ledger_per_snap_ver UNIQUE (financial_period_id, snapshot_version),
    CONSTRAINT chk_ref_ledger_per_snap_status CHECK (status IN ('FINALIZED', 'SUPERSEDED'))
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_per_snap_period ON referral_ledger_period_snapshots(financial_period_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_per_snap_comp ON referral_ledger_period_snapshots(company_id);

-- 3. REFERRAL LEDGER ACCOUNT BALANCE SNAPSHOTS (IMMUTABLE ACCOUNT LINES)
CREATE TABLE IF NOT EXISTS referral_ledger_account_balance_snapshots (
    id BIGSERIAL PRIMARY KEY,
    period_snapshot_id BIGINT NOT NULL REFERENCES referral_ledger_period_snapshots(id) ON DELETE RESTRICT,
    financial_period_id BIGINT NOT NULL REFERENCES referral_financial_periods(id) ON DELETE RESTRICT,
    company_id BIGINT,
    account_code VARCHAR(64) NOT NULL,
    account_name VARCHAR(128) NOT NULL,
    account_type VARCHAR(32) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    opening_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    opening_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    opening_net_balance NUMERIC(18, 4) NOT NULL DEFAULT 0,
    period_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    period_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    period_net_change NUMERIC(18, 4) NOT NULL DEFAULT 0,
    closing_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    closing_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    closing_net_balance NUMERIC(18, 4) NOT NULL DEFAULT 0,
    entry_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_ledger_acct_snap_line UNIQUE (period_snapshot_id, account_code, currency)
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_acct_snap_per ON referral_ledger_account_balance_snapshots(period_snapshot_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_acct_snap_code ON referral_ledger_account_balance_snapshots(account_code, currency);

-- 4. REFERRAL HISTORICAL BALANCE VERIFICATIONS
CREATE TABLE IF NOT EXISTS referral_historical_balance_verifications (
    id BIGSERIAL PRIMARY KEY,
    verification_reference VARCHAR(64) NOT NULL,
    financial_period_id BIGINT NOT NULL REFERENCES referral_financial_periods(id) ON DELETE RESTRICT,
    period_snapshot_id BIGINT NOT NULL REFERENCES referral_ledger_period_snapshots(id) ON DELETE RESTRICT,
    company_id BIGINT,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    outcome VARCHAR(32) NOT NULL,
    recalculated_opening_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    recalculated_opening_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    recalculated_period_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    recalculated_period_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    recalculated_closing_debit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    recalculated_closing_credit NUMERIC(18, 4) NOT NULL DEFAULT 0,
    recalculated_journal_count INTEGER NOT NULL DEFAULT 0,
    recalculated_entry_count INTEGER NOT NULL DEFAULT 0,
    recalculated_integrity_hash VARCHAR(128) NOT NULL,
    hash_matches BOOLEAN NOT NULL DEFAULT FALSE,
    balances_match BOOLEAN NOT NULL DEFAULT FALSE,
    accounts_verified INTEGER NOT NULL DEFAULT 0,
    accounts_mismatched INTEGER NOT NULL DEFAULT 0,
    discrepancy_details TEXT,
    verified_by_user_id BIGINT,
    verified_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_hist_bal_ver_ref UNIQUE (verification_reference),
    CONSTRAINT chk_ref_hist_bal_ver_outcome CHECK (outcome IN ('VERIFIED', 'DISCREPANCY_FOUND', 'VERIFICATION_FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_ref_hist_bal_ver_period ON referral_historical_balance_verifications(financial_period_id, verified_at DESC);
CREATE INDEX IF NOT EXISTS idx_ref_hist_bal_ver_snap ON referral_historical_balance_verifications(period_snapshot_id);
CREATE INDEX IF NOT EXISTS idx_ref_hist_bal_ver_comp ON referral_historical_balance_verifications(company_id);

-- 5. REFERRAL FINANCIAL PERIOD AUDIT LOGS
CREATE TABLE IF NOT EXISTS referral_financial_period_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    financial_period_id BIGINT NOT NULL REFERENCES referral_financial_periods(id) ON DELETE CASCADE,
    action VARCHAR(64) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32),
    performed_by_user_id BIGINT,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ref_fin_period_audit ON referral_financial_period_audit_logs(financial_period_id, created_at DESC);

-- 6. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    52,
    54,
    'V214_1',
    'Referral Financial Period Closing, Ledger Snapshots and Historical Balance Verification',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V214_1_referral_financial_period_closing_snapshots_and_historical_verification')
) ON CONFLICT (version) DO NOTHING;

