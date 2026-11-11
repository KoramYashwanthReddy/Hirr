-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 18: Referral Campaign Approval, Eligibility Policies & Policy Versioning
-- Script: V178_1__referral_campaign_approval_and_policy_versioning.sql
-- =============================================================================

-- =============================================================================
-- 1. REFERRAL POLICY VERSIONS TABLE
-- Immutable versioned governance policies specifying eligibility, approval gates,
-- separation of duties, and operational boundaries.
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    policy_code VARCHAR(64) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    version_number INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    description TEXT,
    cooling_off_period_days INTEGER NOT NULL DEFAULT 180,
    attribution_window_days INTEGER NOT NULL DEFAULT 90,
    probation_period_days INTEGER NOT NULL DEFAULT 90,
    require_campaign_approval BOOLEAN NOT NULL DEFAULT TRUE,
    enforce_separation_of_duties BOOLEAN NOT NULL DEFAULT TRUE,
    allow_external_sourcers BOOLEAN NOT NULL DEFAULT FALSE,
    require_email_domain_match BOOLEAN NOT NULL DEFAULT TRUE,
    max_annual_bounty_payout NUMERIC(14, 2),
    max_campaign_duration_days INTEGER DEFAULT 365,
    require_job_association BOOLEAN NOT NULL DEFAULT TRUE,
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    published_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    retired_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    retired_at TIMESTAMP WITHOUT TIME ZONE,
    policy_checksum VARCHAR(64),
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_ref_policy_company_code_version UNIQUE (company_id, policy_code, version_number),
    CONSTRAINT chk_ref_policy_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),
    CONSTRAINT chk_ref_policy_cooling_off CHECK (cooling_off_period_days >= 0),
    CONSTRAINT chk_ref_policy_attr_window CHECK (attribution_window_days >= 1),
    CONSTRAINT chk_ref_policy_probation CHECK (probation_period_days >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_policy_company_status
    ON referral_policy_versions (company_id, status);

CREATE INDEX IF NOT EXISTS idx_ref_policy_company_code
    ON referral_policy_versions (company_id, policy_code, version_number DESC);

-- Enable Row Level Security (RLS) on referral_policy_versions
ALTER TABLE referral_policy_versions ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_policy_versions'
          AND policyname = 'rls_referral_policy_versions_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_policy_versions_tenant_isolation ON referral_policy_versions
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;

-- =============================================================================
-- 2. EXTEND REFERRAL CAMPAIGNS FOR APPROVAL & POLICY BINDING
-- Add policy_version_id and expand allowed status domain
-- =============================================================================
ALTER TABLE referral_campaigns
    ADD COLUMN IF NOT EXISTS policy_version_id BIGINT REFERENCES referral_policy_versions(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_ref_camp_policy_version
    ON referral_campaigns (company_id, policy_version_id);

-- Update campaign status domain check to incorporate PENDING_APPROVAL, APPROVED, REJECTED
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_camp_status_domain') THEN
        ALTER TABLE referral_campaigns DROP CONSTRAINT chk_ref_camp_status_domain;
    END IF;

    ALTER TABLE referral_campaigns
        ADD CONSTRAINT chk_ref_camp_status_domain
        CHECK (status IN (
            'DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED',
            'SCHEDULED', 'ACTIVE', 'PAUSED', 'CLOSED', 'CANCELLED', 'ARCHIVED'
        ));
END $$;

-- Update campaign lifecycle history check constraint
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_camp_hist_to_status') THEN
        ALTER TABLE referral_campaign_lifecycle_history DROP CONSTRAINT chk_ref_camp_hist_to_status;
    END IF;

    ALTER TABLE referral_campaign_lifecycle_history
        ADD CONSTRAINT chk_ref_camp_hist_to_status
        CHECK (to_status IN (
            'DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED',
            'SCHEDULED', 'ACTIVE', 'PAUSED', 'CLOSED', 'CANCELLED', 'ARCHIVED'
        ));
END $$;

-- =============================================================================
-- 3. REFERRAL CAMPAIGN APPROVALS TABLE
-- Durable audit log of campaign approval requests, reviews, decisions, and separation of duties
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_campaign_approvals (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    policy_version_id BIGINT REFERENCES referral_policy_versions(id) ON DELETE SET NULL,
    decision VARCHAR(32) NOT NULL,
    submitted_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    decided_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    rejection_reason_code VARCHAR(64),
    decision_notes TEXT,
    decided_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ref_camp_appr_decision CHECK (
        decision IN ('SUBMITTED', 'APPROVED', 'REJECTED', 'CHANGES_REQUESTED')
    )
);

CREATE INDEX IF NOT EXISTS idx_ref_camp_appr_camp
    ON referral_campaign_approvals (campaign_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_camp_appr_company_decision
    ON referral_campaign_approvals (company_id, decision, created_at DESC);

-- Enable Row Level Security (RLS) on referral_campaign_approvals
ALTER TABLE referral_campaign_approvals ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_campaign_approvals'
          AND policyname = 'rls_referral_campaign_approvals_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_campaign_approvals_tenant_isolation ON referral_campaign_approvals
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;

-- =============================================================================
-- 4. SEED BASELINE PUBLISHED POLICIES FOR EXISTING COMPANIES (BACKWARD COMPATIBILITY)
-- =============================================================================
INSERT INTO referral_policy_versions (
    company_id, policy_code, policy_name, version_number, status, description,
    cooling_off_period_days, attribution_window_days, probation_period_days,
    require_campaign_approval, enforce_separation_of_duties, allow_external_sourcers,
    require_email_domain_match, max_annual_bounty_payout, max_campaign_duration_days,
    require_job_association, effective_from, policy_checksum, created_at, updated_at, published_at
)
SELECT
    c.id,
    'DEFAULT_POLICY',
    'Standard Corporate Referral Policy (Baseline)',
    1,
    'PUBLISHED',
    'System-generated default referral policy version providing backward compatibility with existing campaigns.',
    COALESCE(p.cooling_off_period_days, 180),
    COALESCE(p.attribution_window_days, 90),
    COALESCE(p.probation_period_days, 90),
    FALSE,  -- Default to false for legacy backward compatibility so pre-existing drafts can activate
    TRUE,   -- Separation of duties active by default
    COALESCE(p.allow_external_sourcers, FALSE),
    COALESCE(p.require_email_domain_match, TRUE),
    p.max_annual_bounty_payout,
    365,
    TRUE,
    CURRENT_TIMESTAMP,
    'a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM companies c
LEFT JOIN company_referral_policies p ON p.company_id = c.id
WHERE NOT EXISTS (
    SELECT 1 FROM referral_policy_versions v
    WHERE v.company_id = c.id AND v.policy_code = 'DEFAULT_POLICY' AND v.version_number = 1
);

-- =============================================================================
-- 5. REGISTER MIGRATION IN LEDGER (Rank 15)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    15,
    'V178_1__referral_campaign_approval_and_policy_versioning.sql',
    18,
    'Referral Campaign Approval, Eligibility Policies & Policy Versioning',
    'a9b8c7d6e5f43210a9b8c7d6e5f43210',
    'SYSTEM_BOOTSTRAP',
    60,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

