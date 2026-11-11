-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 51: Retention Period Tracking & Reward Maturation Engine
-- Script: V211_1__referral_retention_period_tracking_and_reward_maturation_engine.sql
-- =============================================================================

-- 1. REFERRAL REWARD RETENTION POLICIES
CREATE TABLE IF NOT EXISTS referral_reward_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL,
    policy_name VARCHAR(128) NOT NULL,
    company_id BIGINT,
    campaign_id BIGINT,
    retention_days INTEGER NOT NULL DEFAULT 90,
    version_number INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    requires_joining_confirmation BOOLEAN NOT NULL DEFAULT TRUE,
    disqualify_on_early_termination BOOLEAN NOT NULL DEFAULT TRUE,
    deadline_convention VARCHAR(32) NOT NULL DEFAULT 'END_OF_DAY',
    time_zone VARCHAR(32) NOT NULL DEFAULT 'UTC',
    description VARCHAR(512),
    created_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ref_ret_pol_status CHECK (status IN ('DRAFT', 'ACTIVE', 'RETIRED')),
    CONSTRAINT chk_ref_ret_pol_days CHECK (retention_days >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_ref_ret_pol_code_ver 
ON referral_reward_retention_policies (policy_code, COALESCE(company_id, 0), version_number);

CREATE INDEX IF NOT EXISTS idx_ref_ret_pol_comp ON referral_reward_retention_policies(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ret_pol_camp ON referral_reward_retention_policies(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_ret_pol_status ON referral_reward_retention_policies(status);
CREATE INDEX IF NOT EXISTS idx_ref_ret_pol_dates ON referral_reward_retention_policies(effective_from, effective_until);

-- 2. REFERRAL REWARD MATURATION RECORDS
CREATE TABLE IF NOT EXISTS referral_reward_maturation_records (
    id BIGSERIAL PRIMARY KEY,
    maturation_reference VARCHAR(64) NOT NULL,
    payable_id BIGINT NOT NULL,
    allocation_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    referral_submission_id BIGINT NOT NULL,
    beneficiary_user_id BIGINT NOT NULL,
    policy_id BIGINT,
    policy_version INTEGER NOT NULL DEFAULT 1,
    joining_confirmation_id BIGINT,
    retention_start_date DATE NOT NULL,
    retention_days INTEGER NOT NULL,
    maturation_deadline TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    actual_matured_at TIMESTAMP WITHOUT TIME ZONE,
    matured_amount NUMERIC(16,4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'MATURED',
    review_reason TEXT,
    ledger_journal_id BIGINT,
    ledger_journal_number VARCHAR(64),
    idempotency_key VARCHAR(128) NOT NULL,
    batch_execution_id VARCHAR(128),
    processed_by VARCHAR(64) NOT NULL DEFAULT 'SYSTEM_SCHEDULER',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_mat_rec_ref UNIQUE (maturation_reference),
    CONSTRAINT uk_ref_mat_rec_idem UNIQUE (idempotency_key),
    CONSTRAINT uk_ref_mat_rec_payable UNIQUE (payable_id),
    CONSTRAINT chk_ref_mat_rec_status CHECK (status IN ('MATURED', 'HELD_FOR_REVIEW', 'DISQUALIFIED', 'CANCELLED')),
    CONSTRAINT chk_ref_mat_rec_amt CHECK (matured_amount >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_comp ON referral_reward_maturation_records(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_camp ON referral_reward_maturation_records(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_payable ON referral_reward_maturation_records(payable_id);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_alloc ON referral_reward_maturation_records(allocation_id);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_sub ON referral_reward_maturation_records(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_beneficiary ON referral_reward_maturation_records(beneficiary_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_status ON referral_reward_maturation_records(status);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_deadline ON referral_reward_maturation_records(maturation_deadline);
CREATE INDEX IF NOT EXISTS idx_ref_mat_rec_batch ON referral_reward_maturation_records(batch_execution_id);

-- 3. SPEED COMPOSITE INDEX ON PENDING PAYABLES FOR SCHEDULED BATCH DISCOVERY
CREATE INDEX IF NOT EXISTS idx_ref_pend_pay_status_maturation 
ON referral_pending_payables (status, maturation_due_date);

-- 4. SEED PLATFORM DEFAULT 90-DAY RETENTION POLICY
INSERT INTO referral_reward_retention_policies (
    policy_code, policy_name, company_id, campaign_id, retention_days, version_number,
    status, effective_from, requires_joining_confirmation, disqualify_on_early_termination,
    deadline_convention, time_zone, description
) VALUES (
    'STANDARD_90_DAY_RETENTION',
    'Standard 90-Day Employment Retention Policy',
    NULL, NULL, 90, 1,
    'ACTIVE', NOW(), TRUE, TRUE,
    'END_OF_DAY', 'UTC',
    'Standard platform-wide 90-day retention period requiring verified joining'
) ON CONFLICT DO NOTHING;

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
    49,
    51,
    'V211_1',
    'Referral Retention Period Tracking and Reward Maturation Engine',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V211_1_referral_retention_period_tracking_and_reward_maturation_engine')
) ON CONFLICT (version) DO NOTHING;

