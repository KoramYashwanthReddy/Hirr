-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V226.1
-- DOMAIN: TRUSTED_JOB_SEARCH_MIGRATION_SAFETY_AND_DATA_INTEGRITY
-- MODULE: 46 - Database Migration Safety, Data Integrity & Backward Compatibility
-- AUTHOR: HirrApp Enterprise Engineering & Data Integrity Team
-- ==============================================================================

-- 1. FOREIGN KEY INTEGRITY FOR RECRUITER RESPONSIVENESS SNAPSHOTS
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_rrs_company'
    ) THEN
        ALTER TABLE recruiter_responsiveness_snapshots
            ADD CONSTRAINT fk_rrs_company
            FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_rrs_job'
    ) THEN
        ALTER TABLE recruiter_responsiveness_snapshots
            ADD CONSTRAINT fk_rrs_job
            FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE;
    END IF;
END $$;

-- 2. NON-NEGATIVE AND ENUM INTEGRITY CHECK CONSTRAINTS FOR RESPONSIVENESS SNAPSHOTS
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_rrs_sufficiency'
    ) THEN
        ALTER TABLE recruiter_responsiveness_snapshots
            ADD CONSTRAINT chk_rrs_sufficiency
            CHECK (evidence_sufficiency IN ('NO_DATA', 'INSUFFICIENT_EVIDENCE', 'LIMITED_EVIDENCE', 'SUFFICIENT_EVIDENCE', 'HIGH_RELIABILITY'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_rrs_display_mode'
    ) THEN
        ALTER TABLE recruiter_responsiveness_snapshots
            ADD CONSTRAINT chk_rrs_display_mode
            CHECK (public_display_mode IN ('SUPPRESSED', 'LIMITED_CAVEAT', 'FULL_DISPLAY'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_rrs_counts_non_negative'
    ) THEN
        ALTER TABLE recruiter_responsiveness_snapshots
            ADD CONSTRAINT chk_rrs_counts_non_negative
            CHECK (
                total_applications_observed >= 0 AND
                eligible_applications_count >= 0 AND
                responded_applications_count >= 0 AND
                unanswered_applications_count >= 0 AND
                withdrawn_applications_count >= 0
            );
    END IF;
END $$;

-- 3. CHECK CONSTRAINTS FOR APPLICATION RESPONSE COMMITMENTS
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_arc_status'
    ) THEN
        ALTER TABLE application_response_commitments
            ADD CONSTRAINT chk_arc_status
            CHECK (status IN ('UPCOMING', 'MET', 'OVERDUE', 'REVISED', 'CANCELLED'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_arc_type'
    ) THEN
        ALTER TABLE application_response_commitments
            ADD CONSTRAINT chk_arc_type
            CHECK (commitment_type IN ('APPLICATION_SCREENING', 'INTERVIEW_FEEDBACK', 'FINAL_DECISION', 'OFFER_DELIVERY', 'GENERAL_UPDATE'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_arc_revision_count'
    ) THEN
        ALTER TABLE application_response_commitments
            ADD CONSTRAINT chk_arc_revision_count
            CHECK (revision_count >= 0);
    END IF;
END $$;

-- 4. COMPOUND PERFORMANCE INDEXES FOR TIMELINE AND SEARCH ACCELERATION
CREATE INDEX IF NOT EXISTS idx_job_postings_comp_published
    ON job_postings (company_id, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_arc_app_status
    ON application_response_commitments (application_id, status);

CREATE INDEX IF NOT EXISTS idx_rrc_company_job
    ON recruiter_response_commitments (company_id, job_id, status);

-- 5. SAFE NON-DESTRUCTIVE EXPAND-AND-CONTRACT BACKFILL LOGIC
UPDATE job_postings
SET is_salary_disclosed = FALSE
WHERE is_salary_disclosed IS NULL;

UPDATE job_postings
SET work_mode = 'ON_SITE'
WHERE work_mode IS NULL OR work_mode = '';

-- 6. METADATA AND AUDIT COMMENTS
COMMENT ON CONSTRAINT fk_rrs_company ON recruiter_responsiveness_snapshots IS 'Referential integrity cascade to owning company tenant';
COMMENT ON CONSTRAINT fk_rrs_job ON recruiter_responsiveness_snapshots IS 'Referential integrity cascade to owning job posting';
COMMENT ON CONSTRAINT chk_rrs_counts_non_negative ON recruiter_responsiveness_snapshots IS 'Ensures all aggregated volume counts are strictly non-negative';

