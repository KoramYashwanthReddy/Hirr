-- V122_1: Advanced Hiring Requisition, Multi-Stage Approval Workflow & Subscription Entitlements (Module 61)

-- 1. Extend job_requisitions table with headcount, budget, salary and multi-stage workflow metadata
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'headcount_approved'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN headcount_approved INTEGER DEFAULT 1;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'headcount_filled'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN headcount_filled INTEGER NOT NULL DEFAULT 0;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'allocated_budget'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN allocated_budget NUMERIC(15, 2);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'currency'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN currency VARCHAR(10) DEFAULT 'USD';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'min_salary'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN min_salary NUMERIC(15, 2);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'max_salary'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN max_salary NUMERIC(15, 2);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'min_experience_years'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN min_experience_years INTEGER;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'max_experience_years'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN max_experience_years INTEGER;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'education_requirements'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN education_requirements TEXT;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'team'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN team VARCHAR(100);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'current_approval_stage'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN current_approval_stage INTEGER DEFAULT 0;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'total_approval_stages'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN total_approval_stages INTEGER DEFAULT 0;
    END IF;
END $$;

-- Update existing records to synchronize openings_count to headcount_approved if NULL
UPDATE job_requisitions SET headcount_approved = openings_count WHERE headcount_approved IS NULL;

-- 2. Create requisition_approval_stages table
CREATE TABLE IF NOT EXISTS requisition_approval_stages (
    id BIGSERIAL PRIMARY KEY,
    requisition_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    stage_order INTEGER NOT NULL,
    stage_name VARCHAR(100) NOT NULL,
    approver_role VARCHAR(50),
    approver_user_id BIGINT,
    approver_email VARCHAR(120),
    approver_name VARCHAR(120),
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    decision_notes TEXT,
    deadline TIMESTAMP WITHOUT TIME ZONE,
    decided_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_ras_requisition FOREIGN KEY (requisition_id) REFERENCES job_requisitions(id) ON DELETE CASCADE,
    CONSTRAINT uq_ras_req_stage UNIQUE (requisition_id, stage_order)
);

CREATE INDEX IF NOT EXISTS idx_ras_requisition_id ON requisition_approval_stages (requisition_id);
CREATE INDEX IF NOT EXISTS idx_ras_company_status ON requisition_approval_stages (company_id, status);
CREATE INDEX IF NOT EXISTS idx_ras_approver_status ON requisition_approval_stages (approver_user_id, status);

-- 3. Create company_requisition_workflow_templates table
CREATE TABLE IF NOT EXISTS company_requisition_workflow_templates (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    department VARCHAR(100),
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    stages_json TEXT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_crwt_company_dept ON company_requisition_workflow_templates (company_id, department);

-- 4. Upsert Usage Metric for active concurrent requisitions
INSERT INTO billing_usage_metrics (
    metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status, created_at, updated_at, version
) VALUES
    ('company.requisitions.active_concurrent', 'Active Concurrent Job Requisitions', 'Currently active non-terminal job requisitions (DRAFT, SUBMITTED, UNDER_REVIEW, CHANGES_REQUESTED, APPROVED)', 'requisitions', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    metric_type = EXCLUDED.metric_type,
    updated_at = CURRENT_TIMESTAMP;

-- 5. Upsert Module 61 Features into billing_feature_catalog
INSERT INTO billing_feature_catalog (
    feature_key, display_name, description, category, classification, entitlement_type, audience,
    config_schema_json, default_config_json, supported_plans_json, dependencies_json, usage_metric_key, is_mandatory, schema_version, status
) VALUES
(
    'recruiter.requisitions.access',
    'Job Requisitions Management',
    'Core job requisition drafting, submission, tracking and requisition lifecycle management',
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
    'recruiter.requisitions.active_concurrency',
    'Active Concurrent Job Requisitions Quota',
    'Maximum concurrent active job requisitions permissible across the company',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":1000}',
    '{"defaultLimit":5}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access"]',
    'company.requisitions.active_concurrent',
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.requisitions.approval_workflow',
    'Job Requisition Formal Approval Workflow',
    'Single-stage formal approval governance and review lifecycle for requisitions',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.requisitions.multistage_approval',
    'Multi-Stage Requisition Approval Chains',
    'Sequential multi-stage approval workflows, custom approval roles, deadlines and stage feedback',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access","recruiter.requisitions.approval_workflow"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.requisitions.budget_tracking',
    'Requisition Headcount & Budget Allocation Tracking',
    'Authoritative vacancy headcount tracking, allocated budget, salary limits and financial reconciliation',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access"]',
    NULL,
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
    plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
) VALUES
    (8, NULL, 'recruiter.requisitions.access', 'Job Requisitions Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (8, NULL, 'recruiter.requisitions.active_concurrency', 'Active Concurrent Job Requisitions Quota', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (8, NULL, 'recruiter.requisitions.approval_workflow', 'Job Requisition Formal Approval Workflow', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (8, NULL, 'recruiter.requisitions.multistage_approval', 'Multi-Stage Requisition Approval Chains', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (8, NULL, 'recruiter.requisitions.budget_tracking', 'Requisition Headcount & Budget Allocation Tracking', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_unlimited = EXCLUDED.is_unlimited,
    is_included = EXCLUDED.is_included,
    updated_at = CURRENT_TIMESTAMP;

-- 7. Upsert Plan Capabilities for Plan 9 (Employer Enterprise / Pro)
INSERT INTO billing_plan_capabilities (
    plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
) VALUES
    (9, NULL, 'recruiter.requisitions.access', 'Job Requisitions Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (9, NULL, 'recruiter.requisitions.active_concurrency', 'Active Concurrent Job Requisitions Quota', 'NUMERIC_LIMIT', NULL, 50, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (9, NULL, 'recruiter.requisitions.approval_workflow', 'Job Requisition Formal Approval Workflow', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (9, NULL, 'recruiter.requisitions.multistage_approval', 'Multi-Stage Requisition Approval Chains', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    (9, NULL, 'recruiter.requisitions.budget_tracking', 'Requisition Headcount & Budget Allocation Tracking', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_unlimited = EXCLUDED.is_unlimited,
    is_included = EXCLUDED.is_included,
    updated_at = CURRENT_TIMESTAMP;

