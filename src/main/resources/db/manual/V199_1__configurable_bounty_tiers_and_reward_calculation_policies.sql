-- ==============================================================================
-- HIRRAPP MODULE 39: CONFIGURABLE BOUNTY TIERS & REWARD CALCULATION POLICIES
-- Phase 5: Enterprise Bounty Economics & Campaign Budgets
-- ==============================================================================

-- 1. Bounty Policies Master Table
CREATE TABLE IF NOT EXISTS referral_bounty_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    bounty_type VARCHAR(32) NOT NULL DEFAULT 'TIERED_MILESTONE',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    current_version_number INT NOT NULL DEFAULT 1,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    fixed_bounty_amount NUMERIC(16, 2),
    max_bounty_cap NUMERIC(16, 2),
    accumulation_rule VARCHAR(32) NOT NULL DEFAULT 'INCREMENTAL_MILESTONES',
    effective_from TIMESTAMP WITH TIME ZONE,
    effective_to TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT,
    activated_by_user_id BIGINT,
    retired_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_rbp_code UNIQUE (policy_code),
    CONSTRAINT uk_rbp_company_campaign_job UNIQUE (company_id, campaign_id, job_id, name),
    CONSTRAINT chk_rbp_type CHECK (bounty_type IN ('FIXED_AMOUNT', 'TIERED_MILESTONE')),
    CONSTRAINT chk_rbp_status CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'ACTIVE', 'RETIRED', 'EXPIRED')),
    CONSTRAINT chk_rbp_rule CHECK (accumulation_rule IN ('HIGHEST_QUALIFYING_TIER', 'INCREMENTAL_MILESTONES', 'CUMULATIVE')),
    CONSTRAINT chk_rbp_amounts CHECK (
        (fixed_bounty_amount IS NULL OR fixed_bounty_amount >= 0.00) AND
        (max_bounty_cap IS NULL OR max_bounty_cap >= 0.00)
    )
);

CREATE INDEX IF NOT EXISTS idx_rbp_company ON referral_bounty_policies (company_id);
CREATE INDEX IF NOT EXISTS idx_rbp_campaign ON referral_bounty_policies (campaign_id);
CREATE INDEX IF NOT EXISTS idx_rbp_job ON referral_bounty_policies (job_id);
CREATE INDEX IF NOT EXISTS idx_rbp_status ON referral_bounty_policies (status);

-- 2. Immutable Policy Versions Table
CREATE TABLE IF NOT EXISTS referral_bounty_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL REFERENCES referral_bounty_policies(id) ON DELETE CASCADE,
    policy_code VARCHAR(64) NOT NULL,
    version_number INT NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    bounty_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    fixed_bounty_amount NUMERIC(16, 2),
    max_bounty_cap NUMERIC(16, 2),
    accumulation_rule VARCHAR(32) NOT NULL,
    effective_from TIMESTAMP WITH TIME ZONE,
    effective_to TIMESTAMP WITH TIME ZONE,
    published_by_user_id BIGINT,
    change_log TEXT,
    tiers_snapshot JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_rbpv_policy_version UNIQUE (policy_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_rbpv_policy ON referral_bounty_policy_versions (policy_id);
CREATE INDEX IF NOT EXISTS idx_rbpv_company_campaign ON referral_bounty_policy_versions (company_id, campaign_id);

-- 3. Bounty Tier Definitions Table
CREATE TABLE IF NOT EXISTS referral_bounty_tiers (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT REFERENCES referral_bounty_policies(id) ON DELETE CASCADE,
    policy_version_id BIGINT REFERENCES referral_bounty_policy_versions(id) ON DELETE CASCADE,
    tier_code VARCHAR(64) NOT NULL,
    tier_name VARCHAR(128) NOT NULL,
    reward_milestone VARCHAR(64) NOT NULL,
    reward_amount NUMERIC(16, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    tier_order INT NOT NULL DEFAULT 1,
    hold_duration_days INT NOT NULL DEFAULT 30,
    conditions_json JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_rbt_amount CHECK (reward_amount > 0.00),
    CONSTRAINT uk_rbt_policy_tier_code UNIQUE (policy_id, tier_code)
);

CREATE INDEX IF NOT EXISTS idx_rbt_policy ON referral_bounty_tiers (policy_id);
CREATE INDEX IF NOT EXISTS idx_rbt_version ON referral_bounty_tiers (policy_version_id);
CREATE INDEX IF NOT EXISTS idx_rbt_milestone ON referral_bounty_tiers (reward_milestone);

-- 4. Reward Calculation Records Ledger Table
CREATE TABLE IF NOT EXISTS referral_reward_calculations (
    id BIGSERIAL PRIMARY KEY,
    calculation_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    referral_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,
    candidate_id BIGINT,
    policy_id BIGINT NOT NULL REFERENCES referral_bounty_policies(id),
    policy_version_id BIGINT NOT NULL REFERENCES referral_bounty_policy_versions(id),
    policy_version_number INT NOT NULL,
    qualifying_milestone VARCHAR(64) NOT NULL,
    qualifying_tier_code VARCHAR(64),
    calculated_reward_amount NUMERIC(16, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    eligibility_outcome VARCHAR(32) NOT NULL,
    calculation_reason TEXT,
    reward_obligation_reference VARCHAR(128) NOT NULL,
    reservation_reference VARCHAR(64),
    is_reserved BOOLEAN NOT NULL DEFAULT FALSE,
    idempotency_key VARCHAR(128),
    calculated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_rrc_reference UNIQUE (calculation_reference),
    CONSTRAINT uk_rrc_obligation UNIQUE (company_id, reward_obligation_reference),
    CONSTRAINT uk_rrc_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_rrc_amount CHECK (calculated_reward_amount >= 0.00),
    CONSTRAINT chk_rrc_outcome CHECK (eligibility_outcome IN (
        'ELIGIBLE', 'INELIGIBLE', 'EXCLUDED_FRAUD', 'DUPLICATE_OBLIGATION', 'POLICY_NOT_ACTIVE', 'INSUFFICIENT_BUDGET'
    ))
);

CREATE INDEX IF NOT EXISTS idx_rrc_company ON referral_reward_calculations (company_id);
CREATE INDEX IF NOT EXISTS idx_rrc_campaign ON referral_reward_calculations (campaign_id);
CREATE INDEX IF NOT EXISTS idx_rrc_referral ON referral_reward_calculations (referral_id);
CREATE INDEX IF NOT EXISTS idx_rrc_application ON referral_reward_calculations (application_id);
CREATE INDEX IF NOT EXISTS idx_rrc_policy_version ON referral_reward_calculations (policy_id, policy_version_id);

-- 5. Bounty Policy Audit Logs Table
CREATE TABLE IF NOT EXISTS referral_bounty_policy_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    policy_id BIGINT NOT NULL,
    policy_version_number INT,
    action_type VARCHAR(64) NOT NULL,
    performed_by VARCHAR(128) NOT NULL,
    reward_obligation_reference VARCHAR(128),
    details_json JSONB,
    ip_address VARCHAR(45),
    user_agent VARCHAR(255),
    correlation_id VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_rbpal_company ON referral_bounty_policy_audit_logs (company_id);
CREATE INDEX IF NOT EXISTS idx_rbpal_campaign ON referral_bounty_policy_audit_logs (campaign_id);
CREATE INDEX IF NOT EXISTS idx_rbpal_policy ON referral_bounty_policy_audit_logs (policy_id);

-- 6. Catalog Registration
INSERT INTO referral_schema_migrations (version_rank, script_name, module_number, checksum, description, installed_on)
VALUES (
    37,
    'V199_1__configurable_bounty_tiers_and_reward_calculation_policies.sql',
    39,
    'SHA256-M39-CONFIGURABLE-BOUNTY-TIERS-CALCULATION',
    'Module 39: Configurable Bounty Tiers & Reward Calculation Policies',
    CURRENT_TIMESTAMP
)
ON CONFLICT (version_rank) DO UPDATE SET
    script_name = EXCLUDED.script_name,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    installed_on = EXCLUDED.installed_on;

