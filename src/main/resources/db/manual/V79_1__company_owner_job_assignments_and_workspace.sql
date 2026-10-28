-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V79.1
-- DOMAIN: JOB_MANAGEMENT
-- DESCRIPTION: Company Owner Job Management Workspace - Recruiter & Hiring Manager Assignments
-- AUTHOR: HirrApp Database Engineering Team
-- ============================================================================

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_recruiter_id BIGINT;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_recruiter_name VARCHAR(255);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_hiring_manager_id BIGINT;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_hiring_manager_name VARCHAR(255);

CREATE INDEX IF NOT EXISTS idx_job_postings_assigned_recruiter ON job_postings (assigned_recruiter_id);
CREATE INDEX IF NOT EXISTS idx_job_postings_assigned_hm ON job_postings (assigned_hiring_manager_id);
