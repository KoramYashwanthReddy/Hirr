-- =============================================================================
-- Module 11: Job-Specific Referral Campaign Configuration
-- Migration: V171_1__referral_campaign_job_associations.sql
-- Rank: 8 | Module: 11
-- =============================================================================

CREATE TABLE IF NOT EXISTS referral_campaign_jobs (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE RESTRICT,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    display_priority INT NOT NULL DEFAULT 0,
    custom_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ref_camp_job UNIQUE (campaign_id, job_id),
    CONSTRAINT chk_ref_camp_job_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'REMOVED'))
);

-- Compound and single-column indexes for fast tenant filtering & joins
CREATE INDEX IF NOT EXISTS idx_ref_camp_jobs_comp_camp
    ON referral_campaign_jobs (company_id, campaign_id);

CREATE INDEX IF NOT EXISTS idx_ref_camp_jobs_job
    ON referral_campaign_jobs (job_id);

CREATE INDEX IF NOT EXISTS idx_ref_camp_jobs_comp_job
    ON referral_campaign_jobs (company_id, job_id);

CREATE INDEX IF NOT EXISTS idx_ref_camp_jobs_status
    ON referral_campaign_jobs (company_id, campaign_id, status);

-- Multi-tenant Row Level Security
ALTER TABLE referral_campaign_jobs ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_campaign_jobs'
          AND policyname = 'rls_referral_campaign_jobs_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_campaign_jobs_tenant_isolation ON referral_campaign_jobs
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            )
            WITH CHECK (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;

-- Update versioned migration ledger
INSERT INTO referral_schema_migrations (
    version_rank,
    version_script,
    module_number,
    description,
    checksum,
    installed_by,
    execution_time_ms,
    success
) VALUES (
    8,
    'V171_1__referral_campaign_job_associations.sql',
    11,
    'Job-Specific Referral Campaign Configuration',
    'b8c2d1e0f3a45678cd9012e34f56789a',
    'SYSTEM_BOOTSTRAP',
    48,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

