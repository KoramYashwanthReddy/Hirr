-- ==============================================================================
-- HIRRAPP RECRUITMENT APPLICATION SUBMISSION & COOLDOWN MIGRATION: MODULE 13
-- File: V92_1__recruitment_application_submission_and_cooldown.sql
-- Description: Adds candidate snapshot fields to job_applications to preserve
--              historical application submission integrity, adds rejected_at timestamp
--              for exact 90-day cooldown enforcement (REC-001), and adds indexing.
-- ==============================================================================

-- 1. ADD CANDIDATE PROFILE SNAPSHOT AND REJECTION TIMESTAMP COLUMNS
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_name_snapshot VARCHAR(200);
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_email_snapshot VARCHAR(255);
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_phone_snapshot VARCHAR(50);
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP WITHOUT TIME ZONE;

-- 2. BACKFILL REJECTED_AT FOR EXISTING REJECTED APPLICATIONS
DO $$
BEGIN
    UPDATE job_applications ja
    SET rejected_at = COALESCE(ja.updated_at, ja.created_at, CURRENT_TIMESTAMP)
    WHERE ja.status = 'REJECTED'
      AND ja.rejected_at IS NULL;
END $$;

-- 3. BACKFILL PROFILE SNAPSHOTS FOR HISTORICAL APPLICATIONS
DO $$
BEGIN
    UPDATE job_applications ja
    SET candidate_name_snapshot = COALESCE(u.name, TRIM(CONCAT(COALESCE(u.first_name, ''), ' ', COALESCE(u.last_name, '')))),
        candidate_email_snapshot = u.email,
        candidate_phone_snapshot = u.phone
    FROM users u
    WHERE ja.user_id = u.id
      AND ja.candidate_email_snapshot IS NULL;
END $$;

-- 4. CREATE COOLDOWN AND REJECTION LOOKUP ACCELERATION INDEX
CREATE INDEX IF NOT EXISTS idx_job_applications_cooldown_rejected 
    ON job_applications (job_id, user_id, rejected_at DESC) 
    WHERE status = 'REJECTED';

