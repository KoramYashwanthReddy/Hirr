-- V121_1: Super Admin Dynamic Subscription Plan Builder & Feature Configuration (Module 57)

-- 1. Add version column to billing_subscription_plans for optimistic locking if not exists
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'billing_subscription_plans' AND column_name = 'version'
    ) THEN
        ALTER TABLE billing_subscription_plans ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
    END IF;
END $$;

-- 2. Add config_json and is_unlimited to billing_plan_capabilities
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'billing_plan_capabilities' AND column_name = 'config_json'
    ) THEN
        ALTER TABLE billing_plan_capabilities ADD COLUMN config_json TEXT;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'billing_plan_capabilities' AND column_name = 'is_unlimited'
    ) THEN
        ALTER TABLE billing_plan_capabilities ADD COLUMN is_unlimited BOOLEAN NOT NULL DEFAULT FALSE;
    END IF;
END $$;

-- 3. Create unique index on (plan_id, feature_code) for direct plan capabilities if not exists
CREATE UNIQUE INDEX IF NOT EXISTS uq_plan_cap_plan_feature_direct
    ON billing_plan_capabilities (plan_id, feature_code)
    WHERE plan_version_id IS NULL;

DO $$
BEGIN
    UPDATE billing_subscription_plans SET code = code || '-legacy-' || id WHERE code IN ('basic-500', 'preimium-company-658', 'pro-company-800', 'preimium-658') AND id NOT IN (7, 8, 9, 10);
    -- Purge sample plans 7, 8, 9, 10 if present
    DELETE FROM billing_plan_capabilities WHERE plan_id IN (7, 8, 9, 10);
    DELETE FROM billing_subscription_plans WHERE id IN (7, 8, 9, 10) AND code IN ('basic-500', 'preimium-company-658', 'pro-company-800', 'preimium-658');
END $$;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_class WHERE relkind = 'S' AND relname = 'billing_subscription_plans_id_seq') THEN
        PERFORM setval('billing_subscription_plans_id_seq', GREATEST((SELECT COALESCE(MAX(id), 1) FROM billing_subscription_plans), 10));
    END IF;
END $$;

-- 4. Seed Canonical Initial Capabilities for Existing Plans (id = 7, 8, 9, 10) conditionally

-- Plan 7: Basic (INDIVIDUAL_USER / Candidate Free Plan)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 7) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (7, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.applications.submission', 'Candidate Job Application Submissions', 'NUMERIC_LIMIT', NULL, 1, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.applications.active_concurrency', 'Active Concurrent Applications Concurrency Limit', 'NUMERIC_LIMIT', NULL, 1, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.resume.variants', 'Custom Resume Variants Storage', 'NUMERIC_LIMIT', NULL, 1, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.application.planner', 'Application Priority & Deadline Planner', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.interview.practice', 'Interview Prep Library & Practice Tracker', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$;

-- Plan 10: Preimium (INDIVIDUAL_USER / Candidate Premium Plan)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 10) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (10, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.applications.submission', 'Candidate Job Application Submissions', 'NUMERIC_LIMIT', NULL, 50, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.applications.active_concurrency', 'Active Concurrent Applications Concurrency Limit', 'NUMERIC_LIMIT', NULL, 20, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.resume.variants', 'Custom Resume Variants Storage', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.salary.transparency', 'Salary Transparency & Offer Comparison', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.response.commitments', 'Employer Response Commitments SLA Tracking', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.career.passport', 'Candidate Career Passport & Application Kit', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.application.planner', 'Application Priority & Deadline Planner', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.interview.practice', 'Interview Prep Library & Practice Tracker', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.career.analytics', 'Career Progress & Outcome Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$;

-- Plan 8: Preimium (COMPANY / Employer Premium Plan)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 8) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (8, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'platform.company.profiles', 'Verified Employer Profile & Branding', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.jobs.active_concurrency', 'Active Hosted Job Postings Quota', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.jobs.posting_total', 'Total Job Postings Created Per Cycle', 'NUMERIC_LIMIT', NULL, 15, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.seats.team_capacity', 'Recruiter & Hiring Team Seats Quota', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.applications.pipeline_management', 'Candidate Pipeline & Applicant Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'interview.evaluation.structured_scorecards', 'Structured Rubrics & Scorecard Evaluations', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'interview.scheduling.automated_coordination', 'Calendar Synchronization & Multi-Interviewer Scheduling', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$;

-- Plan 9: Pro (COMPANY / Employer Pro Plan)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 9) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (9, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'platform.company.profiles', 'Verified Employer Profile & Branding', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.jobs.active_concurrency', 'Active Hosted Job Postings Quota', 'NUMERIC_LIMIT', NULL, 25, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.jobs.posting_total', 'Total Job Postings Created Per Cycle', 'NUMERIC_LIMIT', NULL, 100, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.seats.team_capacity', 'Recruiter & Hiring Team Seats Quota', 'NUMERIC_LIMIT', NULL, 20, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.applications.pipeline_management', 'Candidate Pipeline & Applicant Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.fair_hiring.blind_screening', 'Fair Hiring Blind Screening & Bias Guardrails', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.talent_pools.basic', 'Recruiter Talent Pools & Cohort Management', 'NUMERIC_LIMIT', NULL, 20, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.talent_pools.rediscovery', 'Advanced Candidate Rediscovery Filters', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'interview.evaluation.structured_scorecards', 'Structured Rubrics & Scorecard Evaluations', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'interview.evaluation.calibration_workspace', 'Collaborative Hiring Calibration & Consensus Workspace', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'interview.scheduling.automated_coordination', 'Calendar Synchronization & Multi-Interviewer Scheduling', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'analytics.reporting.advanced_cohort', 'Advanced Cohort Retention & SLA Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'integration.webhooks.realtime', 'Real-time Outbound Webhook Subscriptions', 'STRUCTURED_CONFIG', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$;

