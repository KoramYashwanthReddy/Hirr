-- ==============================================================================
-- HirrApp Performance, Capacity, and Scalability Tuning (Module 38)
-- Targeted Composite and Filtered Indexes for High-Concurrency Hot Paths
-- ==============================================================================

-- 1. Job Search & Filtering Acceleration
-- Optimizes compound filters on status + published date with experience ranges
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'jobs') THEN
        CREATE INDEX IF NOT EXISTS idx_jobs_status_published_exp 
        ON jobs (status, published_at DESC, min_experience, max_experience)
        WHERE status = 'PUBLISHED';
    END IF;
    
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'job_postings') THEN
        CREATE INDEX IF NOT EXISTS idx_job_postings_search_composite
        ON job_postings (status, created_at DESC, experience_years)
        WHERE status = 'ACTIVE';
    END IF;
END $$;

-- 2. Candidate Search & Active Profile Acceleration
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'user_profiles') THEN
        CREATE INDEX IF NOT EXISTS idx_user_profiles_search_composite
        ON user_profiles (status, updated_at DESC, current_title)
        WHERE status = 'ACTIVE';
    END IF;
END $$;

-- 3. Application Workflow & Pipeline Hot Path Indexing
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'job_applications') THEN
        CREATE INDEX IF NOT EXISTS idx_job_applications_candidate_status
        ON job_applications (candidate_id, status, applied_at DESC);

        CREATE INDEX IF NOT EXISTS idx_job_applications_pipeline_lookup
        ON job_applications (company_id, job_id, current_stage_id, status);
    END IF;
END $$;

-- 4. Transactional Outbox Worker Polling Optimization
-- Partial index to accelerate polling for uncompleted outbox tasks without scanning historical rows
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'outbox_events') THEN
        CREATE INDEX IF NOT EXISTS idx_outbox_events_worker_poll
        ON outbox_events (status, created_at ASC)
        WHERE status IN ('PENDING', 'RETRYING');
    END IF;
END $$;

-- 5. Recommendation Cache Invalidation and High-Throughput Lookup
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'candidate_job_matches') THEN
        CREATE INDEX IF NOT EXISTS idx_candidate_job_matches_top_score
        ON candidate_job_matches (candidate_id, match_score DESC, generated_at DESC);
    END IF;
END $$;
