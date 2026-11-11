-- ============================================================================
-- V176_1: Referral Module 16 - Referral Attribution Persistence & First-Touch Attribution Engine
-- Production-grade PostgreSQL DDL Schema for Enterprise First-Touch Referral Attribution
-- ============================================================================

CREATE TABLE IF NOT EXISTS referral_attributions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    token_id BIGINT NOT NULL,
    referral_link_id BIGINT,
    referrer_user_id BIGINT NOT NULL,
    candidate_user_id BIGINT,
    candidate_email VARCHAR(150),
    job_application_id BIGINT,
    attribution_scope VARCHAR(32) NOT NULL,
    attribution_source VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ATTRIBUTED',
    first_interaction_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    attributed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    application_associated_at TIMESTAMP WITH TIME ZONE,
    attribution_window_days INT NOT NULL DEFAULT 90,
    cooling_off_period_days INT NOT NULL DEFAULT 180,
    visitor_context_token VARCHAR(128),
    idempotency_key VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ref_attr_company FOREIGN KEY (company_id)
        REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_attr_campaign FOREIGN KEY (campaign_id)
        REFERENCES referral_campaigns(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ref_attr_job FOREIGN KEY (job_id)
        REFERENCES job_postings(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_attr_token FOREIGN KEY (token_id)
        REFERENCES referral_tokens(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ref_attr_link FOREIGN KEY (referral_link_id)
        REFERENCES referral_links(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_attr_referrer FOREIGN KEY (referrer_user_id)
        REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ref_attr_candidate FOREIGN KEY (candidate_user_id)
        REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_attr_job_app FOREIGN KEY (job_application_id)
        REFERENCES job_applications(id) ON DELETE SET NULL,

    -- Anti-self-referral invariant (REF-DOM-010)
    CONSTRAINT chk_ref_attr_not_self CHECK (
        candidate_user_id IS NULL OR referrer_user_id <> candidate_user_id
    ),

    -- Attribution scope invariant
    CONSTRAINT chk_ref_attr_scope CHECK (
        attribution_scope IN ('JOB_SPECIFIC', 'CAMPAIGN')
    ),

    -- Attribution source invariant
    CONSTRAINT chk_ref_attr_source CHECK (
        attribution_source IN ('REFERRAL_LINK_CLICK', 'CANDIDATE_REGISTRATION', 'APPLICATION_SUBMISSION', 'MANUAL_CORRECTION')
    ),

    -- Attribution lifecycle status invariant
    CONSTRAINT chk_ref_attr_status CHECK (
        status IN ('PENDING_IDENTITY', 'ATTRIBUTED', 'INELIGIBLE', 'EXPIRED', 'INVALIDATED')
    ),

    -- Attribution window & cooling-off non-negative
    CONSTRAINT chk_ref_attr_window CHECK (attribution_window_days > 0),
    CONSTRAINT chk_ref_attr_cooling CHECK (cooling_off_period_days >= 0)
);

-- ============================================================================
-- First-Touch Invariant: Unique partial indexes enforcing single authoritative attribution
-- ============================================================================

-- 1. Enforce unique first-touch attribution per candidate user for JOB_SPECIFIC scope
CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_attr_job_candidate_user
    ON referral_attributions (company_id, job_id, candidate_user_id)
    WHERE attribution_scope = 'JOB_SPECIFIC' AND candidate_user_id IS NOT NULL AND status IN ('PENDING_IDENTITY', 'ATTRIBUTED');

-- 2. Enforce unique first-touch attribution per candidate user for CAMPAIGN scope
CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_attr_camp_candidate_user
    ON referral_attributions (company_id, campaign_id, candidate_user_id)
    WHERE attribution_scope = 'CAMPAIGN' AND candidate_user_id IS NOT NULL AND status IN ('PENDING_IDENTITY', 'ATTRIBUTED');

-- 3. Enforce unique application association: an application can be attributed at most once
CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_attr_job_application
    ON referral_attributions (job_application_id)
    WHERE job_application_id IS NOT NULL;

-- 4. Idempotency unique constraint (per company tenant)
CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_attr_idempotency
    ON referral_attributions (company_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

-- ============================================================================
-- Performance indexes
-- ============================================================================
CREATE INDEX IF NOT EXISTS idx_ref_attr_token ON referral_attributions(token_id);
CREATE INDEX IF NOT EXISTS idx_ref_attr_company ON referral_attributions(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_attr_campaign ON referral_attributions(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_attr_referrer ON referral_attributions(referrer_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_attr_candidate ON referral_attributions(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_attr_email ON referral_attributions(company_id, lower(candidate_email));
CREATE INDEX IF NOT EXISTS idx_ref_attr_status ON referral_attributions(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_attr_job ON referral_attributions(company_id, job_id);

-- ============================================================================
-- Row-Level Security (RLS) for Multi-Tenant Data Isolation
-- ============================================================================
ALTER TABLE referral_attributions ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_attributions'
          AND policyname = 'rls_referral_attributions_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_attributions_tenant_isolation ON referral_attributions
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;

-- ============================================================================
-- Migration Ledger Registration: Rank 13
-- ============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    13,
    'V176_1__referral_attribution_persistence_and_first_touch_engine.sql',
    16,
    'Referral Attribution Persistence & First-Touch Attribution Engine',
    'e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0',
    'SYSTEM_BOOTSTRAP',
    50,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

