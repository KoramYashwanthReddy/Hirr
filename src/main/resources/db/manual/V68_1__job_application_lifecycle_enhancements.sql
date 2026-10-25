-- ==============================================================================
-- HIRRAPP MICROSERVICES MIGRATION: MODULE 21
-- File: V68_1__job_application_lifecycle_enhancements.sql
-- Description: Job Application Lifecycle, dynamic form answers, tenant links,
--              status history reasons, and duplicate prevention indexes.
-- ==============================================================================

-- 1. Enrich job_applications table with job, company, form version, answers, and optimistic locking
ALTER TABLE job_applications 
    ADD COLUMN IF NOT EXISTS job_id BIGINT,
    ADD COLUMN IF NOT EXISTS company_id BIGINT,
    ADD COLUMN IF NOT EXISTS form_version_id BIGINT,
    ADD COLUMN IF NOT EXISTS form_answers_json TEXT,
    ADD COLUMN IF NOT EXISTS withdrawn_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500),
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1;

-- 2. Foreign keys where applicable
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_applications_job'
    ) THEN
        ALTER TABLE job_applications 
            ADD CONSTRAINT fk_job_applications_job 
            FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_applications_company'
    ) THEN
        ALTER TABLE job_applications 
            ADD CONSTRAINT fk_job_applications_company 
            FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_applications_form_version'
    ) THEN
        ALTER TABLE job_applications 
            ADD CONSTRAINT fk_job_applications_form_version 
            FOREIGN KEY (form_version_id) REFERENCES job_form_versions(id) ON DELETE SET NULL;
    END IF;
END $$;

-- 3. Dedicated indexes for recruiter job filtering, tenant isolation, and duplicate prevention
CREATE INDEX IF NOT EXISTS idx_job_applications_job_id ON job_applications(job_id);
CREATE INDEX IF NOT EXISTS idx_job_applications_company_id ON job_applications(company_id);
CREATE INDEX IF NOT EXISTS idx_job_applications_company_status ON job_applications(company_id, status);
CREATE INDEX IF NOT EXISTS idx_job_applications_job_status ON job_applications(job_id, status);

-- Partial index for fast duplicate active application detection:
CREATE INDEX IF NOT EXISTS idx_job_applications_active_dup 
    ON job_applications(job_id, user_id) 
    WHERE status NOT IN ('WITHDRAWN', 'REJECTED');

-- 4. Enrich application_status_history table with transition reason and actor role
ALTER TABLE application_status_history 
    ADD COLUMN IF NOT EXISTS reason VARCHAR(500),
    ADD COLUMN IF NOT EXISTS actor_role VARCHAR(50);

CREATE INDEX IF NOT EXISTS idx_status_history_changed_by ON application_status_history(changed_by_user_id);
