-- ============================================================================
-- V163_1: Resume Intelligence Module 24 - Administrative Operations, Monitoring & Observability
-- ============================================================================

-- Add correlation_id column to resume_processing_jobs if not exists
ALTER TABLE resume_processing_jobs 
    ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(100);

-- Index for correlation_id lookups
CREATE INDEX IF NOT EXISTS idx_proc_job_correlation 
    ON resume_processing_jobs(correlation_id);

-- Composite index for status and created_at filtering
CREATE INDEX IF NOT EXISTS idx_proc_job_status_created 
    ON resume_processing_jobs(status, created_at DESC);

-- Index for error category analysis
CREATE INDEX IF NOT EXISTS idx_proc_job_error_cat 
    ON resume_processing_jobs(last_error_category);

-- Index for stage status and duration reporting
CREATE INDEX IF NOT EXISTS idx_proc_stage_status_duration 
    ON resume_processing_stages(status, duration_ms);

