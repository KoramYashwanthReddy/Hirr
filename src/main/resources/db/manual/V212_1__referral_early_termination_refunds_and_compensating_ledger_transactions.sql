-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 52: Early Termination, Refunds & Compensating Ledger Transactions
-- Script: V212_1__referral_early_termination_refunds_and_compensating_ledger_transactions.sql
-- =============================================================================

-- 1. REFERRAL REWARD COMPENSATION RECORDS
CREATE TABLE IF NOT EXISTS referral_reward_compensation_records (
    id BIGSERIAL PRIMARY KEY,
    compensation_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    referral_submission_id BIGINT NOT NULL,
    beneficiary_user_id BIGINT NOT NULL,
    early_termination_id BIGINT,
    recruitment_outcome_id BIGINT,
    allocation_id BIGINT,
    payable_id BIGINT,
    retention_policy_id BIGINT,
    original_journal_id BIGINT,
    original_journal_number VARCHAR(64),
    compensating_journal_id BIGINT,
    compensating_journal_number VARCHAR(64),
    trigger_type VARCHAR(32) NOT NULL DEFAULT 'EARLY_TERMINATION',
    decision_outcome VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PROCESSED',
    gross_amount NUMERIC(16,4) NOT NULL,
    net_payable_amount NUMERIC(16,4) NOT NULL,
    tax_withheld_amount NUMERIC(16,4) NOT NULL DEFAULT 0,
    platform_commission_amount NUMERIC(16,4) NOT NULL DEFAULT 0,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    budget_restored BOOLEAN NOT NULL DEFAULT FALSE,
    restored_budget_amount NUMERIC(16,4) DEFAULT 0,
    decision_explanation TEXT,
    notes TEXT,
    processed_by_user_id BIGINT,
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128),
    processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_comp_rec_ref UNIQUE (compensation_reference),
    CONSTRAINT uk_ref_comp_rec_idem UNIQUE (idempotency_key),
    CONSTRAINT uk_ref_comp_rec_term_pay UNIQUE (early_termination_id, payable_id),
    CONSTRAINT chk_ref_comp_rec_status CHECK (status IN ('PROCESSED', 'REQUIRES_REVIEW', 'REJECTED', 'NO_ACTION')),
    CONSTRAINT chk_ref_comp_rec_outcome CHECK (decision_outcome IN (
        'NO_FINANCIAL_ACTION_REQUIRED',
        'UNMATURED_ESCROW_CANCELLED',
        'PENDING_PAYABLE_CORRECTED',
        'COMPENSATING_JOURNAL_POSTED',
        'BUDGET_RECOVERED',
        'HELD_FOR_MANUAL_REVIEW',
        'RECOVERY_REQUIRED_POST_PAYOUT'
    )),
    CONSTRAINT chk_ref_comp_rec_amt CHECK (gross_amount >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_comp ON referral_reward_compensation_records(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_camp ON referral_reward_compensation_records(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_sub ON referral_reward_compensation_records(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_beneficiary ON referral_reward_compensation_records(beneficiary_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_payable ON referral_reward_compensation_records(payable_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_alloc ON referral_reward_compensation_records(allocation_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_orig_jrn ON referral_reward_compensation_records(original_journal_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_comp_jrn ON referral_reward_compensation_records(compensating_journal_id);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_status ON referral_reward_compensation_records(status);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_created ON referral_reward_compensation_records(created_at);

-- 2. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    50,
    52,
    'V212_1',
    'Referral Early Termination, Refunds and Compensating Ledger Transactions',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V212_1_referral_early_termination_refunds_and_compensating_ledger_transactions')
) ON CONFLICT (version) DO NOTHING;

