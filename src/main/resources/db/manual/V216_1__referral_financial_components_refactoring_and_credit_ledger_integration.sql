-- =============================================================================
-- HIRRAPP MODULE 57: Existing Referral Financial Components Refactoring &
--                    Credit Ledger Integration
-- Version: V216_1
-- Module: 57 of 89
-- Description:
--   1. Non-destructive additive credit correlation columns on existing referral
--      eligibility, reward calculation, maturation, and compensation tables.
--   2. Authoritative Hirr Credit Account Positions table (minimal integration
--      boundary for pending, available, reserved, redeemed, expired, and
--      reversed credit tracking per account owner).
--   3. Referral Credit Award Records table for tracking credit-based referral
--      reward obligations from qualification/PENDING through AVAILABLE,
--      CANCELLED, REVERSED, and SUSPENDED_FRAUD_REVIEW.
--   4. Immutable Hirr Credit Ledger Transactions table for append-only credit
--      issuance, maturation, reversal, and administrative adjustments.
-- =============================================================================

-- 1. ADDITIVE CREDIT CORRELATION COLUMNS ON EXISTING REFERRAL REWARD TABLES
ALTER TABLE referral_hiring_reward_eligibilities
    ADD COLUMN IF NOT EXISTS reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    ADD COLUMN IF NOT EXISTS credit_reward_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS credit_award_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_lifecycle_state VARCHAR(32);

ALTER TABLE referral_interview_reward_eligibilities
    ADD COLUMN IF NOT EXISTS reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    ADD COLUMN IF NOT EXISTS credit_reward_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS credit_award_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_lifecycle_state VARCHAR(32);

ALTER TABLE referral_reward_calculations
    ADD COLUMN IF NOT EXISTS reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    ADD COLUMN IF NOT EXISTS credit_reward_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS credit_award_reference VARCHAR(64);

ALTER TABLE referral_reward_maturation_records
    ADD COLUMN IF NOT EXISTS credit_award_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_transaction_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_matured_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS credit_lifecycle_state VARCHAR(32);

ALTER TABLE referral_reward_compensation_records
    ADD COLUMN IF NOT EXISTS credit_award_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_reversal_tx_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_reversed_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS credit_reversal_disposition VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_ref_hire_rew_cred_ref ON referral_hiring_reward_eligibilities(credit_award_reference);
CREATE INDEX IF NOT EXISTS idx_ref_int_rew_cred_ref ON referral_interview_reward_eligibilities(credit_award_reference);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_cred_ref ON referral_reward_maturation_records(credit_award_reference);
CREATE INDEX IF NOT EXISTS idx_ref_comp_rec_cred_ref ON referral_reward_compensation_records(credit_award_reference);

-- 2. HIRR CREDIT ACCOUNT POSITIONS (AUTHORITATIVE CREDIT POSITION BOUNDARY)
CREATE TABLE IF NOT EXISTS hirr_credit_account_positions (
    id BIGSERIAL PRIMARY KEY,
    account_reference VARCHAR(64) NOT NULL,
    account_type VARCHAR(48) NOT NULL,
    owner_user_id BIGINT,
    company_id BIGINT,
    reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    pending_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (pending_credits >= 0.00),
    available_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    reserved_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (reserved_credits >= 0.00),
    redeemed_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (redeemed_credits >= 0.00),
    expired_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (expired_credits >= 0.00),
    reversed_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (reversed_credits >= 0.00),
    unrecovered_redeemed_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (unrecovered_redeemed_credits >= 0.00),
    recovery_restriction_active BOOLEAN NOT NULL DEFAULT FALSE,
    frozen_for_fraud BOOLEAN NOT NULL DEFAULT FALSE,
    allow_negative_balance BOOLEAN NOT NULL DEFAULT FALSE,
    last_transaction_reference VARCHAR(64),
    last_activity_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_hirr_cred_acct_pos_ref UNIQUE (account_reference),
    CONSTRAINT chk_hirr_cred_acct_pos_non_neg CHECK (allow_negative_balance = TRUE OR available_credits >= 0.00)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_acct_pos_indiv
    ON hirr_credit_account_positions(account_type, owner_user_id)
    WHERE account_type = 'INDIVIDUAL_CREDIT_ACCOUNT' AND owner_user_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_acct_pos_company
    ON hirr_credit_account_positions(account_type, company_id)
    WHERE account_type = 'COMPANY_CREDIT_ACCOUNT' AND company_id IS NOT NULL;

-- 3. REFERRAL CREDIT AWARD RECORDS (CREDIT REWARD OBLIGATION & LIFECYCLE)
CREATE TABLE IF NOT EXISTS referral_credit_award_records (
    id BIGSERIAL PRIMARY KEY,
    credit_award_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    referral_submission_id BIGINT NOT NULL,
    referrer_user_id BIGINT NOT NULL,
    candidate_user_id BIGINT,
    account_position_id BIGINT NOT NULL REFERENCES hirr_credit_account_positions(id),
    account_type VARCHAR(48) NOT NULL DEFAULT 'INDIVIDUAL_CREDIT_ACCOUNT',
    source_type VARCHAR(64) NOT NULL,
    source_eligibility_type VARCHAR(64) NOT NULL,
    source_eligibility_id BIGINT,
    qualifying_milestone VARCHAR(64) NOT NULL,
    reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    credit_quantity NUMERIC(16, 2) NOT NULL CHECK (credit_quantity >= 0.00),
    available_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (available_credit_quantity >= 0.00),
    redeemed_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (redeemed_credit_quantity >= 0.00),
    reversed_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (reversed_credit_quantity >= 0.00),
    expired_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (expired_credit_quantity >= 0.00),
    unrecovered_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (unrecovered_credit_quantity >= 0.00),
    lifecycle_state VARCHAR(32) NOT NULL,
    retention_days INTEGER NOT NULL DEFAULT 0,
    retention_starts_at TIMESTAMP WITHOUT TIME ZONE,
    retention_ends_at TIMESTAMP WITHOUT TIME ZONE,
    matured_at TIMESTAMP WITHOUT TIME ZONE,
    expiration_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_or_reversed_at TIMESTAMP WITHOUT TIME ZONE,
    reversal_disposition VARCHAR(64),
    reversal_reason_type VARCHAR(64),
    reversal_reason_notes TEXT,
    fraud_investigation_open BOOLEAN NOT NULL DEFAULT FALSE,
    fraud_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    policy_id BIGINT,
    policy_reference VARCHAR(64),
    policy_version INTEGER NOT NULL DEFAULT 1,
    monetary_allocation_id BIGINT,
    monetary_payable_id BIGINT,
    monetary_correlation_ref VARCHAR(64),
    source_event_id VARCHAR(128),
    idempotency_key VARCHAR(128) NOT NULL,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_cred_award_ref UNIQUE (credit_award_reference),
    CONSTRAINT uk_ref_cred_award_idem UNIQUE (idempotency_key),
    CONSTRAINT uk_ref_cred_award_sub_ms UNIQUE (referral_submission_id, qualifying_milestone, source_eligibility_type)
);

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_comp_state ON referral_credit_award_records(company_id, lifecycle_state);
CREATE INDEX IF NOT EXISTS idx_ref_cred_award_user_state ON referral_credit_award_records(referrer_user_id, lifecycle_state);
CREATE INDEX IF NOT EXISTS idx_ref_cred_award_sub ON referral_credit_award_records(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_cred_award_payable ON referral_credit_award_records(monetary_payable_id);

-- 4. HIRR CREDIT LEDGER TRANSACTIONS (IMMUTABLE APPEND-ONLY CREDIT JOURNAL)
CREATE TABLE IF NOT EXISTS hirr_credit_ledger_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_reference VARCHAR(64) NOT NULL,
    account_position_id BIGINT NOT NULL REFERENCES hirr_credit_account_positions(id),
    account_type VARCHAR(48) NOT NULL,
    owner_user_id BIGINT,
    company_id BIGINT,
    credit_award_id BIGINT REFERENCES referral_credit_award_records(id),
    credit_award_reference VARCHAR(64),
    referral_submission_id BIGINT,
    transaction_type VARCHAR(64) NOT NULL,
    source_type VARCHAR(64) NOT NULL,
    reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    credit_quantity NUMERIC(16, 2) NOT NULL CHECK (credit_quantity >= 0.00),
    pending_before NUMERIC(16, 2) NOT NULL,
    pending_after NUMERIC(16, 2) NOT NULL,
    available_before NUMERIC(16, 2) NOT NULL,
    available_after NUMERIC(16, 2) NOT NULL,
    reserved_before NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    reserved_after NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    lifecycle_state_before VARCHAR(32),
    lifecycle_state_after VARCHAR(32) NOT NULL,
    policy_reference VARCHAR(64),
    policy_version INTEGER,
    monetary_correlation_ref VARCHAR(64),
    compensated_transaction_id BIGINT,
    source_event_reference VARCHAR(128),
    reason TEXT,
    idempotency_key VARCHAR(128) NOT NULL,
    actor_user_id BIGINT,
    actor_role VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_hirr_cred_ledger_tx_ref UNIQUE (transaction_reference),
    CONSTRAINT uk_hirr_cred_ledger_tx_idem UNIQUE (idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_acct_created ON hirr_credit_ledger_transactions(account_position_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_award ON hirr_credit_ledger_transactions(credit_award_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_comp ON hirr_credit_ledger_transactions(company_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_user ON hirr_credit_ledger_transactions(owner_user_id, created_at DESC);

-- 5. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    54,
    57,
    'V216_1',
    'Existing Referral Financial Components Refactoring and Credit Ledger Integration',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V216_1_referral_financial_components_refactoring_and_credit_ledger_integration')
) ON CONFLICT (version) DO NOTHING;

