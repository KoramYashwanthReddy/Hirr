-- ==============================================================================
-- HIRRAPP JOBS DOMAIN MIGRATION: MODULE 07
-- File: V77_1__jobs_lifecycle_scheduling_expiration.sql
-- Description: Job Lifecycle Transitions, Future Scheduling, Automated Expiration,
--              Hiring Manager Requisition Approval, and Lifecycle Indexes.
-- ==============================================================================

-- 1. ENRICH CANONICAL job_postings TABLE WITH LIFECYCLE & SCHEDULING FIELDS
ALTER TABLE job_postings 
    ADD COLUMN IF NOT EXISTS scheduled_publish_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS close_reason VARCHAR(255),
    ADD COLUMN IF NOT EXISTS paused_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS approval_status VARCHAR(50) DEFAULT 'APPROVED',
    ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS approved_by VARCHAR(255),
    ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE;

-- 2. CREATE PERFORMANCE INDEXES FOR SCHEDULER & DISCOVERY FILTERING
CREATE INDEX IF NOT EXISTS idx_job_postings_scheduled ON job_postings(status, scheduled_publish_at);
CREATE INDEX IF NOT EXISTS idx_job_postings_approval_status ON job_postings(approval_status);
