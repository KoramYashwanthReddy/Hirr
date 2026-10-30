-- ==============================================================================
-- MODULE 36: RECRUITMENT CACHING, PERFORMANCE & RESOURCE OPTIMIZATION
-- Safe, additive composite indexes to accelerate recruitment queries and prevent table scans
-- ==============================================================================

-- 1. Accelerate date-range application filtering and funnel aggregations
CREATE INDEX IF NOT EXISTS idx_job_applications_comp_created
    ON job_applications (company_id, created_at DESC);

-- 2. Accelerate scheduled interview queries and conflict lookups by company
CREATE INDEX IF NOT EXISTS idx_interviews_comp_sched
    ON interviews (company_id, scheduled_at ASC);

-- 3. Accelerate offer pipeline queries by company and status
CREATE INDEX IF NOT EXISTS idx_job_offers_comp_status
    ON job_offers (company_id, status);

-- 4. Accelerate offer date-range filtering and velocity calculations
CREATE INDEX IF NOT EXISTS idx_job_offers_comp_created
    ON job_offers (company_id, created_at DESC);

-- 5. Accelerate interview scorecard evaluations and turnaround metrics
CREATE INDEX IF NOT EXISTS idx_interview_evaluations_submitted
    ON interview_evaluations (interview_id, submitted_at DESC);

