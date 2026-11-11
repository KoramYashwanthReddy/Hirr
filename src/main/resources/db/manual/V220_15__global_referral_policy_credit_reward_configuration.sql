-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 84: Global Referral Policy, Credit Reward Configuration & Governance Controls
-- Script: V220_15__global_referral_policy_credit_reward_configuration.sql
-- =============================================================================

CREATE TABLE IF NOT EXISTS global_referral_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    description TEXT,
    active_version_number INTEGER,
    current_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_grp_key ON global_referral_policies(policy_key);
CREATE INDEX IF NOT EXISTS idx_grp_category ON global_referral_policies(category);
CREATE INDEX IF NOT EXISTS idx_grp_status ON global_referral_policies(current_status);

CREATE TABLE IF NOT EXISTS global_referral_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL REFERENCES global_referral_policies(id) ON DELETE CASCADE,
    policy_key VARCHAR(64) NOT NULL,
    version_number INTEGER NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    change_rationale TEXT,

    cooling_off_period_days INTEGER NOT NULL DEFAULT 180,
    attribution_window_days INTEGER NOT NULL DEFAULT 90,
    probation_period_days INTEGER NOT NULL DEFAULT 90,
    allow_external_sourcers BOOLEAN NOT NULL DEFAULT FALSE,
    require_email_domain_match BOOLEAN NOT NULL DEFAULT TRUE,
    attribution_model VARCHAR(32) NOT NULL DEFAULT 'FIRST_TOUCH',
    max_campaign_duration_days INTEGER NOT NULL DEFAULT 365,
    require_job_association BOOLEAN NOT NULL DEFAULT TRUE,

    base_reward_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    interview_micro_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    hiring_milestone_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    max_credit_cap NUMERIC(16, 2),

    retention_days INTEGER NOT NULL DEFAULT 90,
    expiration_days INTEGER NOT NULL DEFAULT 365,
    expiration_policy_type VARCHAR(48) NOT NULL DEFAULT 'DAYS_FROM_AVAILABILITY',

    effective_from TIMESTAMP WITHOUT TIME ZONE,
    effective_until TIMESTAMP WITHOUT TIME ZONE,

    published_by_user_id BIGINT,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    retired_by_user_id BIGINT,
    retired_at TIMESTAMP WITHOUT TIME ZONE,
    version_checksum VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_grp_version UNIQUE (policy_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_grpv_policy_id ON global_referral_policy_versions(policy_id);
CREATE INDEX IF NOT EXISTS idx_grpv_key_ver ON global_referral_policy_versions(policy_key, version_number DESC);
CREATE INDEX IF NOT EXISTS idx_grpv_status ON global_referral_policy_versions(status);
CREATE INDEX IF NOT EXISTS idx_grpv_effective ON global_referral_policy_versions(status, effective_from, effective_until);

CREATE TABLE IF NOT EXISTS global_referral_policy_audits (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(64) NOT NULL,
    version_number INTEGER,
    action VARCHAR(32) NOT NULL,
    operator_user_id BIGINT,
    operator_email VARCHAR(255),
    change_summary TEXT,
    diff_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_grpa_key ON global_referral_policy_audits(policy_key, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_grpa_created ON global_referral_policy_audits(created_at DESC);

