-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 56: Referral Reward Domain Transformation & Unified Hirr Credits Business Rules
-- Script: V215_1__referral_reward_domain_transformation_and_hirr_credits_business_rules.sql
-- =============================================================================

-- 1. ADDITIVE NON-BREAKING CREDIT CONFIGURATION COLUMNS ON EXISTING CAMPAIGN & BOUNTY TABLES
ALTER TABLE referral_campaigns
    ADD COLUMN IF NOT EXISTS reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    ADD COLUMN IF NOT EXISTS default_credit_reward NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS max_credit_reward_cap NUMERIC(16, 2);

ALTER TABLE referral_bounty_rules
    ADD COLUMN IF NOT EXISTS reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    ADD COLUMN IF NOT EXISTS credit_reward_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00;

-- 2. HIRR CREDIT REWARD POLICIES (CONFIGURABLE, VERSIONED CREDIT REWARD DEFINITIONS)
CREATE TABLE IF NOT EXISTS hirr_credit_reward_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT,
    job_id BIGINT,
    policy_code VARCHAR(64) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    policy_version INTEGER NOT NULL DEFAULT 1,
    reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    reward_structure_type VARCHAR(48) NOT NULL DEFAULT 'FIXED_CREDITS',
    target_account_type VARCHAR(48) NOT NULL DEFAULT 'INDIVIDUAL_CREDIT_ACCOUNT',
    base_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    interview_micro_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    hiring_credit_quantity NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    max_credit_cap NUMERIC(16, 2),
    target_milestone VARCHAR(64) NOT NULL DEFAULT 'CANDIDATE_HIRED',
    retention_days INTEGER NOT NULL DEFAULT 90,
    expiration_policy_type VARCHAR(48) NOT NULL DEFAULT 'DAYS_FROM_AVAILABILITY',
    expiration_days INTEGER NOT NULL DEFAULT 365,
    allow_negative_balance_on_reversal BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    conditions_json TEXT,
    idempotency_key VARCHAR(128) NOT NULL,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_hirr_cred_rew_pol_ref UNIQUE (policy_reference),
    CONSTRAINT uk_hirr_cred_rew_pol_idem UNIQUE (idempotency_key),
    CONSTRAINT uk_hirr_cred_rew_pol_ver UNIQUE (company_id, policy_code, policy_version),
    CONSTRAINT chk_hirr_cred_rew_pol_qty CHECK (
        base_credit_quantity >= 0 AND interview_micro_credit_quantity >= 0 AND hiring_credit_quantity >= 0
    ),
    CONSTRAINT chk_hirr_cred_rew_pol_cap CHECK (
        max_credit_cap IS NULL OR max_credit_cap >= base_credit_quantity
    ),
    CONSTRAINT chk_hirr_cred_rew_pol_retention CHECK (retention_days >= 0),
    CONSTRAINT chk_hirr_cred_rew_pol_exp CHECK (expiration_days > 0)
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_rew_pol_comp_camp ON hirr_credit_reward_policies(company_id, campaign_id, status);
CREATE INDEX IF NOT EXISTS idx_hirr_cred_rew_pol_job ON hirr_credit_reward_policies(company_id, job_id, status);
CREATE INDEX IF NOT EXISTS idx_hirr_cred_rew_pol_eff ON hirr_credit_reward_policies(company_id, status, effective_from, effective_to);

-- 3. HIRR CREDIT REDEMPTION PRICING POLICIES (CONFIGURABLE, VERSIONED FEATURE REDEMPTION RULES)
CREATE TABLE IF NOT EXISTS hirr_credit_redemption_pricing_policies (
    id BIGSERIAL PRIMARY KEY,
    pricing_reference VARCHAR(64) NOT NULL,
    policy_code VARCHAR(64) NOT NULL,
    policy_version INTEGER NOT NULL DEFAULT 1,
    feature_type VARCHAR(64) NOT NULL,
    feature_code VARCHAR(64) NOT NULL,
    feature_name VARCHAR(255) NOT NULL,
    allowed_account_type VARCHAR(48) NOT NULL DEFAULT 'INDIVIDUAL_CREDIT_ACCOUNT',
    applicable_plan_code VARCHAR(64),
    credits_required NUMERIC(16, 2) NOT NULL,
    entitlement_quantity INTEGER NOT NULL DEFAULT 1,
    entitlement_duration_days INTEGER,
    max_redemptions_per_period INTEGER,
    requires_reservation BOOLEAN NOT NULL DEFAULT TRUE,
    reservation_ttl_minutes INTEGER NOT NULL DEFAULT 30,
    honor_reserved_price_version BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    activation_conditions_json TEXT,
    idempotency_key VARCHAR(128) NOT NULL,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_hirr_cred_price_pol_ref UNIQUE (pricing_reference),
    CONSTRAINT uk_hirr_cred_price_pol_idem UNIQUE (idempotency_key),
    CONSTRAINT uk_hirr_cred_price_pol_ver UNIQUE (policy_code, policy_version),
    CONSTRAINT chk_hirr_cred_price_pol_credits CHECK (credits_required > 0),
    CONSTRAINT chk_hirr_cred_price_pol_qty CHECK (entitlement_quantity > 0),
    CONSTRAINT chk_hirr_cred_price_pol_ttl CHECK (reservation_ttl_minutes > 0)
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_price_feat_status ON hirr_credit_redemption_pricing_policies(feature_type, feature_code, status);
CREATE INDEX IF NOT EXISTS idx_hirr_cred_price_acct_status ON hirr_credit_redemption_pricing_policies(allowed_account_type, status);

-- 4. HIRR CREDIT DOMAIN AUDIT LOGS
CREATE TABLE IF NOT EXISTS hirr_credit_domain_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    audit_reference VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id BIGINT,
    company_id BIGINT,
    actor_user_id BIGINT,
    actor_role VARCHAR(64),
    action VARCHAR(64) NOT NULL,
    previous_state TEXT,
    new_state TEXT,
    reason TEXT,
    correlation_id VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_hirr_cred_dom_audit_ref UNIQUE (audit_reference)
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_dom_audit_entity ON hirr_credit_domain_audit_logs(entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_hirr_cred_dom_audit_comp ON hirr_credit_domain_audit_logs(company_id, created_at DESC);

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
    53,
    56,
    'V215_1',
    'Referral Reward Domain Transformation and Unified Hirr Credits Business Rules',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V215_1_referral_reward_domain_transformation_and_hirr_credits_business_rules')
) ON CONFLICT (version) DO NOTHING;

