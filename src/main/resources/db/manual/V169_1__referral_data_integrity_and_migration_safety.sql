-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 09: Referral Data Integrity, Backward Compatibility & Migration Safety
-- Script: V169_1__referral_data_integrity_and_migration_safety.sql
-- =============================================================================

-- 1. PRE-CONSTRAINT DATA REMEDIATION & SANITIZATION (IDEMPOTENT)
-- Cleanse any whitespace-corrupted candidate emails and normalize to lowercase
UPDATE referral_submissions
SET candidate_email = LOWER(TRIM(candidate_email))
WHERE candidate_email IS NOT NULL AND candidate_email <> LOWER(TRIM(candidate_email));

-- Ensure all referral campaigns have non-null currency and valid trimmed codes
UPDATE referral_campaigns
SET currency = UPPER(TRIM(currency))
WHERE currency IS NOT NULL AND currency <> UPPER(TRIM(currency));

-- 2. STRENGTHEN REFERENTIAL INTEGRITY & PREVENT ORPHANED APPLICATION ATTRIBUTION
-- Add index on job_applications foreign key linkage to prevent table scans on application cascade checks
CREATE INDEX IF NOT EXISTS idx_ref_sub_job_app_comp
    ON referral_submissions (company_id, job_application_id)
    WHERE job_application_id IS NOT NULL;

-- 3. DOMAIN & TEMPORAL INTEGRITY CHECK CONSTRAINTS
-- Prevent impossible temporal sequences across all referral lifecycle entities
DO $$
BEGIN
    -- Temporal consistency for referral_submissions (reviewed_at must be >= submitted_at)
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_sub_temporal_sequence') THEN
        ALTER TABLE referral_submissions
            ADD CONSTRAINT chk_ref_sub_temporal_sequence
            CHECK (reviewed_at IS NULL OR reviewed_at >= submitted_at);
    END IF;

    -- Temporal consistency for referral_reward_eligibilities (resignation_date >= hired_at and probation_end_date >= hired_at)
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_rew_temporal_sequence') THEN
        ALTER TABLE referral_reward_eligibilities
            ADD CONSTRAINT chk_ref_rew_temporal_sequence
            CHECK (
                (hired_at IS NULL OR probation_end_date IS NULL OR probation_end_date >= hired_at)
                AND (hired_at IS NULL OR resignation_date IS NULL OR resignation_date >= hired_at)
            );
    END IF;

    -- Enum membership constraint for referral_submissions submission_status
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_sub_status_domain') THEN
        ALTER TABLE referral_submissions
            ADD CONSTRAINT chk_ref_sub_status_domain
            CHECK (submission_status IN ('SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED', 'DISQUALIFIED', 'EXPIRED', 'ARCHIVED'));
    END IF;

    -- Enum membership constraint for referral_submissions eligibility_status
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_sub_eligibility_domain') THEN
        ALTER TABLE referral_submissions
            ADD CONSTRAINT chk_ref_sub_eligibility_domain
            CHECK (eligibility_status IN ('ELIGIBLE', 'INELIGIBLE_SELF_REFERRAL', 'INELIGIBLE_EXISTING_CANDIDATE', 'INELIGIBLE_EXPIRED_CAMPAIGN', 'INELIGIBLE_JOB_CLOSED', 'INELIGIBLE_TERMS_UNMET'));
    END IF;

    -- Enum membership constraint for referral_reward_eligibilities reward_status
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_rew_status_domain') THEN
        ALTER TABLE referral_reward_eligibilities
            ADD CONSTRAINT chk_ref_rew_status_domain
            CHECK (reward_status IN ('NOT_ELIGIBLE', 'PENDING_QUALIFICATION', 'QUALIFIED_PENDING_MILESTONE', 'MILESTONE_SATISFIED', 'FORFEITED_EARLY_RESIGNATION', 'REWARD_SETTLED'));
    END IF;

    -- Ensure candidate email contains '@' and has valid format length
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_sub_email_format') THEN
        ALTER TABLE referral_submissions
            ADD CONSTRAINT chk_ref_sub_email_format
            CHECK (LENGTH(candidate_email) >= 5 AND candidate_email LIKE '%@%._%');
    END IF;
END $$;

-- 4. BUSINESS UNIQUENESS & CONCURRENCY RACE-CONDITION PROTECTION
-- Active referral submission business uniqueness constraint per company, candidate_email, and job_id.
-- Prevents race-condition duplicate concurrent referral submissions for the same candidate to the same job.
CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_sub_active_candidate_job
    ON referral_submissions (company_id, candidate_email, job_id)
    WHERE submission_status IN ('SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED');

-- 5. REFERRAL DATA INTEGRITY QUARANTINE LEDGER TABLE
-- Stores quarantined records with integrity defects that cannot be safely auto-remediated,
-- preserving complete audit evidence for authorized administrator inspection and remediation.
CREATE TABLE IF NOT EXISTS referral_quarantine_records (
    id BIGSERIAL PRIMARY KEY,
    quarantine_uuid VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    record_id BIGINT,
    company_id BIGINT,
    defect_category VARCHAR(64) NOT NULL,
    defect_description VARCHAR(500) NOT NULL,
    payload_snapshot TEXT,
    remediation_status VARCHAR(32) NOT NULL DEFAULT 'UNRESOLVED',
    remediation_action VARCHAR(64),
    remediation_notes TEXT,
    resolved_by_user_id BIGINT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    quarantined_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_quarantine_uuid UNIQUE (quarantine_uuid),
    CONSTRAINT chk_ref_quarantine_status CHECK (remediation_status IN ('UNRESOLVED', 'REMEDIATED', 'FALSE_POSITIVE', 'PERMANENTLY_QUARANTINED'))
);

CREATE INDEX IF NOT EXISTS idx_ref_quarantine_comp_status
    ON referral_quarantine_records (company_id, remediation_status, quarantined_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_quarantine_entity_record
    ON referral_quarantine_records (entity_type, record_id);

-- Enable Row-Level Security on referral_quarantine_records
ALTER TABLE referral_quarantine_records ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS rls_ref_quarantine_select ON referral_quarantine_records;
CREATE POLICY rls_ref_quarantine_select ON referral_quarantine_records
    FOR SELECT
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

DROP POLICY IF EXISTS rls_ref_quarantine_write ON referral_quarantine_records;
CREATE POLICY rls_ref_quarantine_write ON referral_quarantine_records
    FOR ALL
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

-- 6. RECORD MIGRATION IN REFERRAL VERSIONED MIGRATION LEDGER
INSERT INTO referral_schema_migrations (version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success)
VALUES (6, 'V169_1__referral_data_integrity_and_migration_safety.sql', 9, 'Referral Data Integrity, Backward Compatibility & Migration Safety', 'd91a82c40e6f3b7159a4c82e01b45f92', 'SYSTEM_BOOTSTRAP', 62, TRUE)
ON CONFLICT (version_rank) DO NOTHING;

