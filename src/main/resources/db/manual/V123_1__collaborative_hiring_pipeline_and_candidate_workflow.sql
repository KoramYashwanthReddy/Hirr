-- =====================================================================================
-- Migration V123_1: Collaborative Hiring Pipeline, Candidate Workflow & Subscription Entitlements
-- HirrApp Module 62
-- =====================================================================================

-- 1. Extend job_applications table with hiring manager assignment, tags, and next action tracking
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'assigned_hiring_manager_id'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN assigned_hiring_manager_id BIGINT;
        CREATE INDEX IF NOT EXISTS idx_job_applications_hiring_mgr ON job_applications(assigned_hiring_manager_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'hiring_manager_assigned_at'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN hiring_manager_assigned_at TIMESTAMP;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'hiring_manager_assigned_by_id'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN hiring_manager_assigned_by_id BIGINT;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'candidate_tags'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN candidate_tags VARCHAR(500);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'next_action'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN next_action VARCHAR(255);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'next_action_due_at'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN next_action_due_at TIMESTAMP;
        CREATE INDEX IF NOT EXISTS idx_job_applications_next_due ON job_applications(next_action_due_at);
    END IF;
END $$;

-- 2. Create application_collaboration_comments table for internal team discussions
CREATE TABLE IF NOT EXISTS application_collaboration_comments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    author_user_id BIGINT NOT NULL,
    author_name VARCHAR(150) NOT NULL,
    author_role VARCHAR(50) NOT NULL,
    comment_text TEXT NOT NULL,
    visibility VARCHAR(30) DEFAULT 'TEAM' NOT NULL,
    is_edited BOOLEAN DEFAULT FALSE NOT NULL,
    edited_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_app_collab_comments_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_collab_comments_app_created ON application_collaboration_comments(application_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_app_collab_comments_company ON application_collaboration_comments(company_id);
CREATE INDEX IF NOT EXISTS idx_app_collab_comments_author ON application_collaboration_comments(author_user_id);

-- 3. Create application_followup_tasks table for task management and deadlines
CREATE TABLE IF NOT EXISTS application_followup_tasks (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    assigned_user_id BIGINT NOT NULL,
    assigned_user_name VARCHAR(150),
    assigned_user_role VARCHAR(50),
    priority VARCHAR(20) DEFAULT 'MEDIUM' NOT NULL,
    status VARCHAR(30) DEFAULT 'PENDING' NOT NULL,
    due_at TIMESTAMP,
    completed_at TIMESTAMP,
    completed_by_user_id BIGINT,
    created_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_app_followup_tasks_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_followup_tasks_app_status ON application_followup_tasks(application_id, status);
CREATE INDEX IF NOT EXISTS idx_app_followup_tasks_company_assignee ON application_followup_tasks(company_id, assigned_user_id);
CREATE INDEX IF NOT EXISTS idx_app_followup_tasks_due_status ON application_followup_tasks(due_at, status);

-- 4. Upsert usage metric into billing_usage_metrics
INSERT INTO billing_usage_metrics (
    metric_key, display_name, description, measurement_unit, metric_type, aggregation_method,
    is_billable, is_quota_limited, status, created_at, updated_at
) VALUES (
    'company.pipeline.bulk_operations_executed',
    'Bulk Candidate Operations Executed',
    'Total count of safe bulk status moves, assignments, or task generations executed in recruitment pipeline',
    'OPERATIONS',
    'EVENT_COUNT',
    'SUM',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
) ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    aggregation_method = EXCLUDED.aggregation_method,
    updated_at = CURRENT_TIMESTAMP;

-- 5. Upsert 6 Feature Keys into billing_feature_catalog
INSERT INTO billing_feature_catalog (
    feature_key, display_name, description, category, classification, entitlement_type, audience,
    config_schema_json, default_config_json, supported_plans_json, dependencies_json, usage_metric_key, is_mandatory, schema_version, status
) VALUES
(
    'recruiter.pipeline.collaborative_workspace',
    'Collaborative Hiring Pipeline Workspace',
    'Core collaborative pipeline board & list views, dual recruiter & hiring-manager assignments, and candidate ownership tracking',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '[]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.advanced_filters',
    'Advanced Candidate Pipeline Filtering & Saved Views',
    'Multi-attribute filtering by hiring manager, review status, deadline proximity, candidate tags, and last activity',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.internal_comments',
    'Internal Collaborative Candidate Comments & Threads',
    'Protected internal discussion threads, comments, and review notes excluded from candidate visibility',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.followup_tasks',
    'Candidate Follow-up Tasks & Deadline Management',
    'Actionable follow-up tasks, priority levels, due date tracking, and overdue deadline indicators',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.bulk_operations',
    'Safe Bulk Candidate Pipeline Operations',
    'Batch stage moves, bulk recruiter/hiring manager assignments, bulk tag management, and batch task creation',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.bulk_batch_limit',
    'Bulk Operation Maximum Batch Size Limit',
    'Maximum number of candidate applications allowed to be processed in a single bulk action',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":500}',
    '{"defaultLimit":10}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    'company.pipeline.bulk_operations_executed',
    false,
    1,
    'ACTIVE'
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    supported_plans_json = EXCLUDED.supported_plans_json,
    dependencies_json = EXCLUDED.dependencies_json,
    usage_metric_key = EXCLUDED.usage_metric_key,
    updated_at = CURRENT_TIMESTAMP;

-- 6. Upsert Plan Capabilities for Plan 8 (Employer Starter / Free / Standard)
INSERT INTO billing_plan_capabilities (
    plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
) VALUES
(8, 'recruiter.pipeline.collaborative_workspace', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(8, 'recruiter.pipeline.advanced_filters', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(8, 'recruiter.pipeline.internal_comments', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(8, 'recruiter.pipeline.followup_tasks', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(8, 'recruiter.pipeline.bulk_operations', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(8, 'recruiter.pipeline.bulk_batch_limit', 'NUMERIC_LIMIT', true, 10, true, '{"defaultLimit":10}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    value_type = EXCLUDED.value_type,
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    config_json = EXCLUDED.config_json,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- 7. Upsert Plan Capabilities for Plan 9 (Employer Enterprise / Pro / Custom)
INSERT INTO billing_plan_capabilities (
    plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
) VALUES
(9, 'recruiter.pipeline.collaborative_workspace', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(9, 'recruiter.pipeline.advanced_filters', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(9, 'recruiter.pipeline.internal_comments', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(9, 'recruiter.pipeline.followup_tasks', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(9, 'recruiter.pipeline.bulk_operations', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(9, 'recruiter.pipeline.bulk_batch_limit', 'NUMERIC_LIMIT', true, 100, true, '{"defaultLimit":100}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    value_type = EXCLUDED.value_type,
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    config_json = EXCLUDED.config_json,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;
