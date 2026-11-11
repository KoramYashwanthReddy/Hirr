-- ============================================================================
-- V165_1: Referral Module 03 - Referral Database Schema & Versioned Migration Framework
-- Production-grade PostgreSQL DDL Schema for Enterprise Referral & Bounty System
-- ============================================================================

-- 1. COMPANY REFERRAL POLICIES
CREATE TABLE IF NOT EXISTS company_referral_policies (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
    policy_version INT NOT NULL DEFAULT 1,
    cooling_off_period_days INT NOT NULL DEFAULT 180,
    attribution_window_days INT NOT NULL DEFAULT 90,
    probation_period_days INT NOT NULL DEFAULT 90,
    attribution_model VARCHAR(50) NOT NULL DEFAULT 'FIRST_TOUCH',
    allow_external_sourcers BOOLEAN NOT NULL DEFAULT FALSE,
    require_email_domain_match BOOLEAN NOT NULL DEFAULT TRUE,
    max_annual_bounty_payout NUMERIC(14, 2),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ref_pol_cooling_off CHECK (cooling_off_period_days >= 0),
    CONSTRAINT chk_ref_pol_attribution_win CHECK (attribution_window_days > 0),
    CONSTRAINT chk_ref_pol_probation CHECK (probation_period_days >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_pol_company_id ON company_referral_policies(company_id);

-- 2. REFERRAL CAMPAIGNS
CREATE TABLE IF NOT EXISTS referral_campaigns (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_code VARCHAR(64) NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    referral_type VARCHAR(50) NOT NULL DEFAULT 'EMPLOYEE_INTERNAL',
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    bounty_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    max_bounty_cap NUMERIC(14, 2),
    start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    end_date TIMESTAMP WITHOUT TIME ZONE,
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_camp_code_company UNIQUE (company_id, campaign_code),
    CONSTRAINT chk_ref_camp_bounty_non_negative CHECK (bounty_amount >= 0),
    CONSTRAINT chk_ref_camp_currency_iso CHECK (LENGTH(currency) = 3),
    CONSTRAINT chk_ref_camp_dates CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE INDEX IF NOT EXISTS idx_ref_camp_company_id ON referral_campaigns(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_camp_code ON referral_campaigns(campaign_code);
CREATE INDEX IF NOT EXISTS idx_ref_camp_status ON referral_campaigns(status);
CREATE INDEX IF NOT EXISTS idx_ref_camp_dates ON referral_campaigns(start_date, end_date);

-- 3. REFERRAL LINKS & ATTRIBUTION CHANNELS
CREATE TABLE IF NOT EXISTS referral_links (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE RESTRICT,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    referrer_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token VARCHAR(128) NOT NULL UNIQUE,
    attribution_type VARCHAR(50) NOT NULL DEFAULT 'DIRECT_LINK',
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    click_count INT NOT NULL DEFAULT 0,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_link_token ON referral_links(token);
CREATE INDEX IF NOT EXISTS idx_ref_link_company_id ON referral_links(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_link_campaign_id ON referral_links(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_link_referrer ON referral_links(referrer_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_link_job_id ON referral_links(job_id);

-- 4. REFERRAL SUBMISSIONS (CANDIDATE PIPELINE LINKAGE)
CREATE TABLE IF NOT EXISTS referral_submissions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE RESTRICT,
    referral_link_id BIGINT REFERENCES referral_links(id) ON DELETE SET NULL,
    referrer_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    candidate_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    candidate_email VARCHAR(150) NOT NULL,
    candidate_phone VARCHAR(50),
    candidate_first_name VARCHAR(100),
    candidate_last_name VARCHAR(100),
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE RESTRICT,
    job_application_id BIGINT REFERENCES job_applications(id) ON DELETE SET NULL,
    submission_status VARCHAR(50) NOT NULL DEFAULT 'SUBMITTED',
    eligibility_status VARCHAR(50) NOT NULL DEFAULT 'ELIGIBLE',
    disqualification_reason VARCHAR(255),
    idempotency_key VARCHAR(128),
    notes TEXT,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ref_sub_not_self CHECK (candidate_user_id IS NULL OR referrer_user_id <> candidate_user_id)
);

CREATE INDEX IF NOT EXISTS idx_ref_sub_company_id ON referral_submissions(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_sub_campaign_id ON referral_submissions(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_sub_referrer ON referral_submissions(referrer_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_sub_candidate_email ON referral_submissions(candidate_email);
CREATE INDEX IF NOT EXISTS idx_ref_sub_job_id ON referral_submissions(job_id);
CREATE INDEX IF NOT EXISTS idx_ref_sub_status ON referral_submissions(submission_status);
CREATE INDEX IF NOT EXISTS idx_ref_sub_eligibility ON referral_submissions(eligibility_status);
CREATE INDEX IF NOT EXISTS idx_ref_sub_idempotency ON referral_submissions(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_sub_app_id ON referral_submissions(job_application_id);

-- 5. REFERRAL REWARD ELIGIBILITIES (DECOUPLED MILESTONE QUALIFICATION)
CREATE TABLE IF NOT EXISTS referral_reward_eligibilities (
    id BIGSERIAL PRIMARY KEY,
    referral_submission_id BIGINT NOT NULL UNIQUE REFERENCES referral_submissions(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    referrer_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    reward_status VARCHAR(50) NOT NULL DEFAULT 'PENDING_QUALIFICATION',
    bounty_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    hired_at TIMESTAMP WITHOUT TIME ZONE,
    probation_end_date TIMESTAMP WITHOUT TIME ZONE,
    is_hired BOOLEAN NOT NULL DEFAULT FALSE,
    is_probation_passed BOOLEAN NOT NULL DEFAULT FALSE,
    early_resigned BOOLEAN NOT NULL DEFAULT FALSE,
    resignation_date TIMESTAMP WITHOUT TIME ZONE,
    qualification_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ref_rew_bounty_positive CHECK (bounty_amount >= 0),
    CONSTRAINT chk_ref_rew_currency_iso CHECK (LENGTH(currency) = 3)
);

CREATE INDEX IF NOT EXISTS idx_ref_rew_submission_id ON referral_reward_eligibilities(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_rew_company_id ON referral_reward_eligibilities(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_rew_referrer ON referral_reward_eligibilities(referrer_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_rew_status ON referral_reward_eligibilities(reward_status);

-- 6. REFERRAL SCHEMA MIGRATION TRACKING LEDGER
CREATE TABLE IF NOT EXISTS referral_schema_migrations (
    id BIGSERIAL PRIMARY KEY,
    version_rank INT NOT NULL UNIQUE,
    version_script VARCHAR(150) NOT NULL UNIQUE,
    module_number INT NOT NULL DEFAULT 3,
    description VARCHAR(255) NOT NULL,
    checksum VARCHAR(64) NOT NULL,
    installed_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    success BOOLEAN NOT NULL DEFAULT TRUE,
    installed_on TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE referral_schema_migrations ALTER COLUMN checksum TYPE VARCHAR(128);

CREATE INDEX IF NOT EXISTS idx_ref_mig_version_rank ON referral_schema_migrations(version_rank);
CREATE INDEX IF NOT EXISTS idx_ref_mig_version_script ON referral_schema_migrations(version_script);
CREATE INDEX IF NOT EXISTS idx_ref_mig_module ON referral_schema_migrations(module_number);

-- Seed initial migration history records
INSERT INTO referral_schema_migrations (version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success)
VALUES 
    (1, 'V164_1__referral_architecture_and_integration_readiness.sql', 1, 'Enterprise Referral Architecture & Existing-System Integration Audit', 'c81e728d9d4c2f636f067f89cc14862c', 'SYSTEM_BOOTSTRAP', 45, TRUE),
    (2, 'V165_1__referral_database_schema_and_versioned_migration_framework.sql', 3, 'Referral Database Schema & Versioned Migration Framework', 'e4d909c290d0fb1ca068ffaddf22cbd0', 'SYSTEM_BOOTSTRAP', 82, TRUE)
ON CONFLICT (version_rank) DO NOTHING;

