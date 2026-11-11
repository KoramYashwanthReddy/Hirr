-- =============================================================================
-- Migration: V197_1__company_referral_funding_and_available_balance_management.sql
-- Module 37: Company Referral Funding & Available Balance Management
-- Phase 5 — Enterprise Bounty Economics & Campaign Budgets
-- =============================================================================

-- 1. CREATE COMPANY REFERRAL FUNDING ACCOUNTS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS company_referral_funding_accounts (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    account_number VARCHAR(64) NOT NULL UNIQUE,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    total_funded_balance NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    reserved_balance NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    restricted_balance NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    available_balance NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    lifetime_funded NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    lifetime_disbursed NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    version BIGINT NOT NULL DEFAULT 0,
    created_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_comp_ref_funding_account_comp_curr UNIQUE (company_id, currency),
    CONSTRAINT chk_rfa_status CHECK (status IN ('PENDING_SETUP', 'ACTIVE', 'RESTRICTED', 'SUSPENDED', 'CLOSED')),
    CONSTRAINT chk_rfa_balances CHECK (available_balance >= 0 AND reserved_balance >= 0 AND restricted_balance >= 0 AND total_funded_balance >= 0),
    CONSTRAINT chk_rfa_math CHECK (available_balance = (total_funded_balance - reserved_balance - restricted_balance))
);

CREATE INDEX IF NOT EXISTS idx_comp_rfa_company ON company_referral_funding_accounts(company_id);
CREATE INDEX IF NOT EXISTS idx_comp_rfa_status ON company_referral_funding_accounts(status);
CREATE INDEX IF NOT EXISTS idx_comp_rfa_curr ON company_referral_funding_accounts(currency);

-- 2. CREATE COMPANY REFERRAL FUNDING TRANSACTIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS company_referral_funding_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_reference VARCHAR(64) NOT NULL UNIQUE,
    funding_account_id BIGINT NOT NULL REFERENCES company_referral_funding_accounts(id) ON DELETE RESTRICT,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    transaction_type VARCHAR(32) NOT NULL DEFAULT 'DEPOSIT',
    status VARCHAR(32) NOT NULL DEFAULT 'INITIATED',
    amount NUMERIC(16, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    funding_method VARCHAR(32) NOT NULL DEFAULT 'GATEWAY_CHECKOUT',
    payment_gateway_provider VARCHAR(32),
    gateway_order_id VARCHAR(128),
    gateway_payment_id VARCHAR(128),
    gateway_signature VARCHAR(256),
    idempotency_key VARCHAR(128) UNIQUE,
    failure_reason VARCHAR(256),
    notes TEXT,
    initiated_by_user_id BIGINT NOT NULL,
    verified_by_user_id BIGINT,
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_rft_type CHECK (transaction_type IN ('DEPOSIT', 'ADJUSTMENT', 'REVERSAL', 'REFUND')),
    CONSTRAINT chk_rft_status CHECK (status IN ('INITIATED', 'PENDING_VERIFICATION', 'SUCCEEDED', 'FAILED', 'CANCELLED', 'REVERSED')),
    CONSTRAINT chk_rft_amount CHECK (amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_comp_rft_company ON company_referral_funding_transactions(company_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_comp_rft_account ON company_referral_funding_transactions(funding_account_id, status);
CREATE INDEX IF NOT EXISTS idx_comp_rft_idem ON company_referral_funding_transactions(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_comp_rft_ref ON company_referral_funding_transactions(transaction_reference);
CREATE INDEX IF NOT EXISTS idx_comp_rft_gateway_order ON company_referral_funding_transactions(gateway_order_id);
CREATE INDEX IF NOT EXISTS idx_comp_rft_gateway_pay ON company_referral_funding_transactions(gateway_payment_id);

-- 3. CREATE FUNDING EVENT IDEMPOTENCY TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS company_referral_funding_idempotency (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    transaction_reference VARCHAR(64),
    request_hash VARCHAR(128),
    response_payload TEXT,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_comp_rf_idem_key ON company_referral_funding_idempotency(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_comp_rf_idem_comp ON company_referral_funding_idempotency(company_id);

-- 4. CREATE COMPANY REFERRAL BALANCE AUDIT LOGS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS company_referral_balance_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    audit_uuid VARCHAR(64) NOT NULL UNIQUE,
    funding_account_id BIGINT NOT NULL REFERENCES company_referral_funding_accounts(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    transaction_id BIGINT REFERENCES company_referral_funding_transactions(id) ON DELETE SET NULL,
    action_type VARCHAR(64) NOT NULL,
    previous_total_funded NUMERIC(16, 2) NOT NULL,
    new_total_funded NUMERIC(16, 2) NOT NULL,
    previous_available NUMERIC(16, 2) NOT NULL,
    new_available NUMERIC(16, 2) NOT NULL,
    previous_reserved NUMERIC(16, 2) NOT NULL,
    new_reserved NUMERIC(16, 2) NOT NULL,
    delta_amount NUMERIC(16, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    actor_user_id BIGINT,
    actor_email VARCHAR(255),
    reason TEXT,
    ip_address VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_comp_rf_audit_acct ON company_referral_balance_audit_logs(funding_account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_comp_rf_audit_comp ON company_referral_balance_audit_logs(company_id);

-- 5. RECORD SCHEMA MIGRATION INTO REFERRAL CATALOG
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank,
    version_script,
    module_number,
    description,
    checksum,
    installed_by,
    execution_time_ms,
    success
) VALUES (
    35,
    'V197_1__company_referral_funding_and_available_balance_management.sql',
    37,
    'Module 37 — Company Referral Funding & Available Balance Management schema',
    'sha256_v197_company_referral_funding_available_balance',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;
