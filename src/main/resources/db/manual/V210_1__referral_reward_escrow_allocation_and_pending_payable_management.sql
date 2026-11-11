-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 50: Referral Reward Escrow Allocation & Pending Payable Management
-- Script: V210_1__referral_reward_escrow_allocation_and_pending_payable_management.sql
-- =============================================================================

-- 1. REFERRAL REWARD ESCROW ALLOCATIONS
CREATE TABLE IF NOT EXISTS referral_reward_escrow_allocations (
    id BIGSERIAL PRIMARY KEY,
    allocation_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    referral_submission_id BIGINT NOT NULL,
    reward_eligibility_id BIGINT,
    reward_type VARCHAR(64) NOT NULL DEFAULT 'HIRING_MILESTONE',
    beneficiary_user_id BIGINT NOT NULL,
    reservation_id BIGINT,
    reservation_reference VARCHAR(64),
    reward_obligation_reference VARCHAR(128) NOT NULL,
    gross_amount NUMERIC(16,4) NOT NULL,
    platform_fee_amount NUMERIC(16,4) NOT NULL DEFAULT 0.0000,
    withholding_tax_amount NUMERIC(16,4) NOT NULL DEFAULT 0.0000,
    net_payable_amount NUMERIC(16,4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'ALLOCATED',
    bounty_rule_version INTEGER NOT NULL DEFAULT 1,
    tax_policy_version INTEGER,
    tax_classification_reference VARCHAR(128),
    ledger_journal_id BIGINT,
    ledger_journal_number VARCHAR(64),
    idempotency_key VARCHAR(128) NOT NULL,
    source_event_id VARCHAR(128),
    correlation_id VARCHAR(128),
    allocation_reason TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    allocated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_escrow_alloc_ref UNIQUE (allocation_reference),
    CONSTRAINT uk_ref_escrow_alloc_idem UNIQUE (idempotency_key),
    CONSTRAINT uk_ref_escrow_alloc_obligation UNIQUE (company_id, reward_obligation_reference),
    CONSTRAINT chk_ref_escrow_alloc_math CHECK (gross_amount = net_payable_amount + withholding_tax_amount + platform_fee_amount),
    CONSTRAINT chk_ref_escrow_alloc_nonneg CHECK (gross_amount > 0 AND net_payable_amount >= 0 AND withholding_tax_amount >= 0 AND platform_fee_amount >= 0),
    CONSTRAINT chk_ref_escrow_alloc_status CHECK (status IN ('PENDING', 'ALLOCATED', 'HELD_IN_ESCROW', 'MATURED', 'RELEASED', 'CANCELLED', 'FORFEITED'))
);

CREATE INDEX IF NOT EXISTS idx_ref_escrow_alloc_comp ON referral_reward_escrow_allocations(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_alloc_camp ON referral_reward_escrow_allocations(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_alloc_sub ON referral_reward_escrow_allocations(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_alloc_beneficiary ON referral_reward_escrow_allocations(beneficiary_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_alloc_status ON referral_reward_escrow_allocations(status);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_alloc_res ON referral_reward_escrow_allocations(reservation_id);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_alloc_created ON referral_reward_escrow_allocations(created_at);

-- 2. REFERRAL PENDING PAYABLES
CREATE TABLE IF NOT EXISTS referral_pending_payables (
    id BIGSERIAL PRIMARY KEY,
    payable_reference VARCHAR(64) NOT NULL,
    allocation_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    beneficiary_user_id BIGINT NOT NULL,
    referral_submission_id BIGINT NOT NULL,
    reward_obligation_reference VARCHAR(128) NOT NULL,
    gross_amount NUMERIC(16,4) NOT NULL,
    tax_withheld_amount NUMERIC(16,4) NOT NULL DEFAULT 0.0000,
    net_payable_amount NUMERIC(16,4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_MATURATION',
    retention_days INTEGER NOT NULL DEFAULT 30,
    maturation_due_date TIMESTAMP WITHOUT TIME ZONE,
    ledger_journal_id BIGINT,
    ledger_journal_number VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_pend_pay_ref UNIQUE (payable_reference),
    CONSTRAINT uk_ref_pend_pay_alloc UNIQUE (allocation_id),
    CONSTRAINT uk_ref_pend_pay_obligation UNIQUE (company_id, reward_obligation_reference),
    CONSTRAINT chk_ref_pend_pay_status CHECK (status IN ('PENDING_MATURATION', 'READY_FOR_PAYOUT', 'PAID', 'CANCELLED', 'FORFEITED')),
    CONSTRAINT chk_ref_pend_pay_nonneg CHECK (gross_amount > 0 AND net_payable_amount >= 0 AND tax_withheld_amount >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_pend_pay_comp ON referral_pending_payables(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_pend_pay_camp ON referral_pending_payables(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_pend_pay_beneficiary ON referral_pending_payables(beneficiary_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_pend_pay_status ON referral_pending_payables(status);
CREATE INDEX IF NOT EXISTS idx_ref_pend_pay_maturation ON referral_pending_payables(maturation_due_date);
CREATE INDEX IF NOT EXISTS idx_ref_pend_pay_sub ON referral_pending_payables(referral_submission_id);

-- 3. REFERRAL ESCROW AUDIT LOGS
CREATE TABLE IF NOT EXISTS referral_escrow_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    allocation_id BIGINT,
    payable_id BIGINT,
    company_id BIGINT NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32),
    actor_id BIGINT,
    actor_type VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
    reason TEXT,
    idempotency_key VARCHAR(128),
    correlation_id VARCHAR(128),
    details_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ref_escrow_audit_alloc ON referral_escrow_audit_logs(allocation_id);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_audit_comp ON referral_escrow_audit_logs(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_escrow_audit_created ON referral_escrow_audit_logs(created_at);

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
    48,
    50,
    'V210_1',
    'Referral Reward Escrow Allocation and Pending Payable Management',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V210_1_referral_reward_escrow_allocation_and_pending_payable_management')
) ON CONFLICT (version) DO NOTHING;

