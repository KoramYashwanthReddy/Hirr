-- =============================================================================
-- HIRRAPP MODULE 72: Credit Transaction History, Statements & Audit Evidence Management
-- Version: V220_11
-- Module: 72 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_wallet_statements for persistent record of generated
--      monthly, custom, and periodic credit statements with opening/closing balances,
--      period movement totals, and export tracking.
--   2. Additional performance indexes on hirr_credit_ledger_transactions for
--      bounded statement generation, chronological historical queries, and
--      reconciliation evidence linking.
--   3. Schema migration registry entry for Module 72 (V220_11).
-- =============================================================================

-- 1. HIRR CREDIT WALLET STATEMENTS
CREATE TABLE IF NOT EXISTS hirr_credit_wallet_statements (
    id BIGSERIAL PRIMARY KEY,
    statement_reference VARCHAR(64) NOT NULL,

    account_position_id BIGINT NOT NULL,
    wallet_reference VARCHAR(64) NOT NULL,
    account_type VARCHAR(48) NOT NULL,
    company_id BIGINT,
    owner_user_id BIGINT,

    period_type VARCHAR(32) NOT NULL DEFAULT 'MONTHLY',
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,

    opening_available_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    opening_pending_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    opening_reserved_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,

    closing_available_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    closing_pending_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    closing_reserved_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,

    total_credits_earned NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    total_credits_matured NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    total_credits_consumed NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    total_credits_refunded NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    total_credits_reversed NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    total_credits_expired NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    net_available_delta NUMERIC(16, 2) NOT NULL DEFAULT 0.00,

    total_transactions_count INTEGER NOT NULL DEFAULT 0,
    unrecovered_deficit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    recovery_restriction_active BOOLEAN NOT NULL DEFAULT FALSE,

    generated_by_user_id BIGINT,
    generated_by_role VARCHAR(64),
    statement_status VARCHAR(32) NOT NULL DEFAULT 'COMMITTED',
    notes TEXT,

    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_wallet_stmt_ref UNIQUE (statement_reference),
    CONSTRAINT uk_hc_wallet_stmt_acct_period UNIQUE (account_position_id, period_type, period_start, period_end)
);

CREATE INDEX IF NOT EXISTS idx_hc_wallet_stmt_acct_created
    ON hirr_credit_wallet_statements(account_position_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hc_wallet_stmt_comp_created
    ON hirr_credit_wallet_statements(company_id, created_at DESC)
    WHERE company_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_wallet_stmt_user_created
    ON hirr_credit_wallet_statements(owner_user_id, created_at DESC)
    WHERE owner_user_id IS NOT NULL;

-- 2. ENHANCE INDEXES ON HIRR_CREDIT_LEDGER_TRANSACTIONS FOR CHRONOLOGICAL AUDIT & STATEMENTS
CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_acct_asc
    ON hirr_credit_ledger_transactions(account_position_id, created_at ASC);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_acct_type_created
    ON hirr_credit_ledger_transactions(account_position_id, transaction_type, created_at DESC);

-- 3. REGISTER MIGRATION IN REFERRAL_SCHEMA_MIGRATIONS
INSERT INTO referral_schema_migrations (
    version_rank,
    version_code,
    module_number,
    description,
    script_name,
    checksum,
    installed_by,
    execution_time_ms,
    success
) VALUES (
    68,
    'V220_11',
    72,
    'Credit Transaction History Statements and Audit Evidence Management',
    'V220_11__credit_transaction_history_statements_and_audit_evidence.sql',
    'SHA256:V220_11_CREDIT_TRANSACTION_HISTORY_STATEMENTS_AUDIT_EVIDENCE_MODULE_72',
    CURRENT_USER,
    30,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

