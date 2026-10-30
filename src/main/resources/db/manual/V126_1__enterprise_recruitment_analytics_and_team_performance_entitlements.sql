-- ==============================================================================
-- MODULE 65: Enterprise Recruitment Analytics, Team Performance & Subscription Entitlement Management
-- Migration: V126_1__enterprise_recruitment_analytics_and_team_performance_entitlements.sql
-- ==============================================================================

-- 1. Performance optimization indexes for recruitment analytics queries
CREATE INDEX IF NOT EXISTS idx_job_applications_comp_job_created 
    ON job_applications(company_id, job_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_job_applications_comp_recruiter_status
    ON job_applications(company_id, assigned_recruiter_id, status);

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_created_status
    ON job_offers(company_id, created_at DESC, status);

-- 2. Register Module 65 Usage Metric in billing_usage_metrics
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
    'company.analytics.reports_exported',
    'Exported Analytics Reports',
    'Count of recruitment analytics and funnel reports exported to CSV per monthly billing cycle',
    'reports',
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

-- 3. Register Module 65 Subscription Features in billing_feature_catalog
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
    'analytics.reporting.standard',
    'Standard Recruitment Pipeline Analytics',
    'Basic company recruitment overview, active job metrics, and high-level candidate counts',
    'ANALYTICS_REPORTING',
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
    'analytics.recruitment.advanced_funnel',
    'Detailed Hiring Funnel & Stage Conversions',
    'Stage-by-stage hiring funnel analysis, drop-off rates, and granular candidate lifecycle conversions',
    'ANALYTICS_REPORTING',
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
    'analytics.recruitment.time_metrics',
    'Time-to-Hire & Stage-Duration Analytics',
    'Time-to-screen, time-to-interview, time-to-offer, and time-to-hire percentiles and SLA metrics',
    'ANALYTICS_REPORTING',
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
    'analytics.recruitment.team_performance',
    'Recruiter Workload & Hiring Team Activity',
    'Operational recruiter workloads, unreviewed application counts, and overdue evaluation tracking',
    'ANALYTICS_REPORTING',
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
    'analytics.recruitment.job_outcomes',
    'Job Performance & Hiring Outcome Analytics',
    'Job-level conversion drilldowns, offer acceptance analysis, and hiring decision outcome reports',
    'ANALYTICS_REPORTING',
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
    'analytics.recruitment.export',
    'Report Export & Data Extraction',
    'Export sanitized CSV reports for recruitment funnel, applications, and team workloads',
    'ANALYTICS_REPORTING',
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
    'analytics.recruitment.monthly_export_limit',
    'Monthly Exported Report Quota',
    'Maximum number of analytics reports exported to CSV per billing cycle',
    'ANALYTICS_REPORTING',
    'QUOTA',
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

-- 4. Configure Plan Capabilities for Plan 8 (Employer Starter / Free)
-- Plan 8 gets standard overview and a modest export limit, but premium analytics are disabled.
INSERT INTO billing_plan_capabilities (
    plan_id,
    feature_code,
    feature_name,
    value_type,
    boolean_value,
    numeric_limit,
    is_included,
    is_unlimited,
    status,
    created_at,
    updated_at,
    version
)
VALUES
(8, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(8, 'analytics.recruitment.advanced_funnel', 'Detailed Hiring Funnel & Stage Conversions', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(8, 'analytics.recruitment.time_metrics', 'Time-to-Hire & Stage-Duration Analytics', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(8, 'analytics.recruitment.team_performance', 'Recruiter Workload & Hiring Team Activity', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(8, 'analytics.recruitment.job_outcomes', 'Job Performance & Hiring Outcome Analytics', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(8, 'analytics.recruitment.export', 'Report Export & Data Extraction', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(8, 'analytics.recruitment.monthly_export_limit', 'Monthly Exported Report Quota', 'NUMERIC', true, 10, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    is_unlimited = EXCLUDED.is_unlimited,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- 5. Configure Plan Capabilities for Plan 9 (Employer Enterprise / Pro)
-- Plan 9 gets full access to all enterprise analytics, durations, workloads, and unlimited exports.
INSERT INTO billing_plan_capabilities (
    plan_id,
    feature_code,
    feature_name,
    value_type,
    boolean_value,
    numeric_limit,
    is_included,
    is_unlimited,
    status,
    created_at,
    updated_at,
    version
)
VALUES
(9, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(9, 'analytics.recruitment.advanced_funnel', 'Detailed Hiring Funnel & Stage Conversions', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(9, 'analytics.recruitment.time_metrics', 'Time-to-Hire & Stage-Duration Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(9, 'analytics.recruitment.team_performance', 'Recruiter Workload & Hiring Team Activity', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(9, 'analytics.recruitment.job_outcomes', 'Job Performance & Hiring Outcome Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(9, 'analytics.recruitment.export', 'Report Export & Data Extraction', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
(9, 'analytics.recruitment.monthly_export_limit', 'Monthly Exported Report Quota', 'NUMERIC', true, 999999, true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    is_unlimited = EXCLUDED.is_unlimited,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

