-- ==============================================================================
-- MODULE 63: Advanced Interview Evaluation, Scorecards, Hiring Decisions & Subscription Entitlement Management
-- Migration: V124_1__advanced_interview_evaluation_scorecards_and_hiring_decisions.sql
-- ==============================================================================

-- 1. Enhance scorecards table for job-specific evaluation templates and custom rubrics
ALTER TABLE scorecards
    ADD COLUMN IF NOT EXISTS job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS is_custom BOOLEAN DEFAULT FALSE NOT NULL;

CREATE INDEX IF NOT EXISTS idx_scorecards_job_id ON scorecards(job_id);

-- 2. Enhance interviews table for SLA deadline tracking and reminder notifications
ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS evaluation_deadline_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS reminder_sent_count INTEGER DEFAULT 0 NOT NULL,
    ADD COLUMN IF NOT EXISTS last_reminded_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_interviews_eval_deadline ON interviews(company_id, status, evaluation_deadline_at);

-- 3. Enhance interview_evaluations table for direct company tenancy and confidential feedback
ALTER TABLE interview_evaluations
    ADD COLUMN IF NOT EXISTS company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS is_confidential BOOLEAN DEFAULT FALSE NOT NULL;

CREATE INDEX IF NOT EXISTS idx_interview_eval_company_id ON interview_evaluations(company_id);

-- Backfill company_id in interview_evaluations from parent interview record
UPDATE interview_evaluations ie
SET company_id = i.company_id
FROM interviews i
WHERE ie.interview_id = i.id AND ie.company_id IS NULL;

-- 4. Register Module 63 Usage Metric in billing_usage_metrics
INSERT INTO billing_usage_metrics (
    metric_key,
    display_name,
    description,
    measurement_unit,
    metric_type,
    aggregation_method,
    is_billable,
    is_quota_limited,
    status,
    created_at,
    updated_at
)
VALUES (
    'company.evaluations.submitted',
    'Interview Evaluations Submitted',
    'Count of completed candidate interview evaluation scorecards submitted by company interviewers',
    'evaluations',
    'EVENT_COUNT',
    'COUNT',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    metric_type = EXCLUDED.metric_type,
    aggregation_method = EXCLUDED.aggregation_method,
    is_billable = EXCLUDED.is_billable,
    is_quota_limited = EXCLUDED.is_quota_limited,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- 5. Register Module 63 Subscription Features in billing_feature_catalog
INSERT INTO billing_feature_catalog (
    feature_key,
    display_name,
    description,
    category,
    classification,
    entitlement_type,
    audience,
    status,
    is_mandatory,
    schema_version,
    created_at,
    updated_at
)
VALUES
(
    'interview.evaluation.structured_scorecards',
    'Structured Rubrics & Scorecard Evaluations',
    'Core structured evaluation rubrics and scorecard submissions across interview rounds',
    'INTERVIEW_CALIBRATION',
    'CORE',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.custom_templates',
    'Custom Evaluation Templates & Rubrics',
    'Create and manage job-specific interview scorecards, customized competency criteria, and rating scales',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.completion_tracking',
    'Evaluation SLA Tracking & Automated Reminders',
    'Track pending and overdue interviewer feedback with deadline SLAs and reminder notifications',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.consolidated_workspace',
    'Consolidated Evaluation & Consensus Scoring Workspace',
    'Consolidate multi-round interview scorecards, deterministic consensus scores, and explainable recommendations',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.decisions.approval_workflows',
    'Multi-Stage Hiring Decision Approval Workflows',
    'Govern hiring decisions through multi-tier approvals, overrides, audit trails, and offer eligibility verification',
    'INTERVIEW_CALIBRATION',
    'ENTERPRISE',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.monthly_evaluation_limit',
    'Monthly Submitted Evaluation Quota',
    'Maximum number of interview evaluation scorecards submitted per monthly billing cycle',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'NUMERIC_LIMIT',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- 6. Configure Plan Capabilities for Plan 8 (Employer Starter) and Plan 9 (Employer Enterprise)
-- Plan 8: Starter / Premium (Basic evaluation enabled, custom templates and advanced workflows restricted, 25 evaluations/mo)
INSERT INTO billing_plan_capabilities (
    plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
) VALUES
    (8, 'interview.evaluation.structured_scorecards', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.evaluation.custom_templates', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.evaluation.completion_tracking', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.evaluation.consolidated_workspace', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.decisions.approval_workflows', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.evaluation.monthly_evaluation_limit', 'NUMERIC_LIMIT', true, 25, true, '{"defaultLimit":25}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    value_type = EXCLUDED.value_type,
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    config_json = EXCLUDED.config_json,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- Plan 9: Enterprise / Pro (Full evaluation capabilities, custom rubrics, reminders, approval workflows, 500 evaluations/mo)
INSERT INTO billing_plan_capabilities (
    plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
) VALUES
    (9, 'interview.evaluation.structured_scorecards', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.evaluation.custom_templates', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.evaluation.completion_tracking', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.evaluation.consolidated_workspace', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.decisions.approval_workflows', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.evaluation.monthly_evaluation_limit', 'NUMERIC_LIMIT', true, 500, true, '{"defaultLimit":500}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    value_type = EXCLUDED.value_type,
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    config_json = EXCLUDED.config_json,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;
