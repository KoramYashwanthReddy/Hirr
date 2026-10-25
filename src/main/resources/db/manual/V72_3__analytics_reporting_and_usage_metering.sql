-- ====================================================================
-- HIRRAPP DATABASE MIGRATION
-- Module 33: Analytics, Reporting, and Usage Metering
-- Version: V72_3
-- Description: Indexes for analytics aggregation and canonical recruitment usage metrics
-- ====================================================================

-- 1. Analytics Aggregation Indexes for Multi-Tenant Job Applications
CREATE INDEX IF NOT EXISTS idx_job_app_comp_created_status
    ON job_applications (company_id, created_at, status);

CREATE INDEX IF NOT EXISTS idx_job_app_comp_applied_status
    ON job_applications (company_id, applied_date, status);

CREATE INDEX IF NOT EXISTS idx_job_app_job_created_status
    ON job_applications (job_id, created_at, status);

-- 2. Analytics Aggregation Indexes for Multi-Tenant Job Postings
CREATE INDEX IF NOT EXISTS idx_job_post_comp_status_created
    ON job_postings (company_id, status, created_at);

-- 3. Analytics Aggregation Indexes for Multi-Tenant Interviews
CREATE INDEX IF NOT EXISTS idx_interviews_app_status_time
    ON interviews (application_id, status, scheduled_at);

-- 4. Seed Canonical Recruitment Usage Metrics into billing_usage_metrics
-- Ensures UsageMeteringService recognizes meterable product actions
INSERT INTO billing_usage_metrics (
    metric_key, display_name, description, measurement_unit,
    metric_type, aggregation_method, is_billable, is_quota_limited,
    status, created_at, updated_at, version
) VALUES
(
    'JOB_POSTING_PUBLISHED',
    'Active Job Postings Published',
    'Durable count of jobs published by company against plan quotas',
    'POSTING',
    'EVENT_COUNT',
    'SUM',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
),
(
    'APPLICATION_SUBMITTED',
    'Applications Processed',
    'Candidate job applications submitted and processed through company pipeline',
    'APPLICATION',
    'EVENT_COUNT',
    'SUM',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
),
(
    'INTERVIEW_SCHEDULED',
    'Interviews Scheduled',
    'Recruiter and candidate interviews scheduled through the platform',
    'INTERVIEW',
    'EVENT_COUNT',
    'SUM',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
),
(
    'RESUME_SEARCH_EXECUTED',
    'Resume Discovery Searches',
    'Candidate resume searches and profile discoveries executed by recruiters',
    'SEARCH',
    'EVENT_COUNT',
    'SUM',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
),
(
    'INTEGRATION_SYNC_EXECUTED',
    'External Integration Syncs',
    'Outbound webhook deliveries and third-party integration synchronizations',
    'SYNC',
    'EVENT_COUNT',
    'SUM',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    updated_at = CURRENT_TIMESTAMP;
