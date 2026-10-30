-- ==============================================================================
-- MODULE 64: Advanced Interview Scheduling, Candidate Communication & Subscription Entitlement Management
-- Migration: V125_1__advanced_interview_scheduling_and_communication_entitlements.sql
-- ==============================================================================

-- 1. Enhance interviews table with reschedule tracking telemetry
ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS reschedule_count INTEGER DEFAULT 0 NOT NULL,
    ADD COLUMN IF NOT EXISTS last_rescheduled_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_interviews_reschedule_count ON interviews(company_id, reschedule_count);

-- 2. Register Module 64 Usage Metric in billing_usage_metrics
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
    'company.interviews.scheduled',
    'Scheduled Interviews Count',
    'Count of candidate interviews scheduled per monthly billing cycle',
    'interviews',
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

-- 3. Register Module 64 Subscription Features in billing_feature_catalog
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
    'interview.scheduling.conflict_detection',
    'Advanced Conflict Detection & Availability Matrix',
    'Real-time multi-calendar conflict detection, working hours enforcement, and exception windows',
    'INTERVIEW_SCHEDULING',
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
    'interview.scheduling.custom_timezones',
    'Timezone Translation & Global Scheduling',
    'Automated multi-timezone translation, DST transitions, and international candidate coordination',
    'INTERVIEW_SCHEDULING',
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
    'interview.scheduling.multi_interviewer',
    'Multi-Interviewer Panel Coordination',
    'Coordinate panel interviews, multi-interviewer schedules, and collaborative assignments',
    'INTERVIEW_SCHEDULING',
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
    'interview.communication.custom_templates',
    'Custom Interview Communication Templates',
    'Customizable email and notification templates for interview invitations, updates, and cancellations',
    'INTERVIEW_COMMUNICATION',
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
    'interview.communication.automated_reminders',
    'Automated Candidate & Interviewer Reminders',
    'Configurable automated interview reminder notifications and deadline alerts',
    'INTERVIEW_COMMUNICATION',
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
    'interview.scheduling.monthly_scheduled_limit',
    'Monthly Scheduled Interview Quota',
    'Maximum number of interviews scheduled per monthly billing cycle',
    'INTERVIEW_SCHEDULING',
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

-- 4. Configure Plan Capabilities for Plan 8 (Employer Starter) and Plan 9 (Employer Enterprise)
-- Plan 8: Starter / Free (Basic conflict detection & reminders, standard UTC timezone, single interviewer, default templates, 50 interviews/mo)
INSERT INTO billing_plan_capabilities (
    plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
) VALUES
    (8, 'interview.scheduling.conflict_detection', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.scheduling.custom_timezones', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.scheduling.multi_interviewer', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.communication.custom_templates', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.communication.automated_reminders', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (8, 'interview.scheduling.monthly_scheduled_limit', 'NUMERIC_LIMIT', true, 50, true, '{"defaultLimit":50}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    value_type = EXCLUDED.value_type,
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    config_json = EXCLUDED.config_json,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

-- Plan 9: Enterprise / Pro (All scheduling capabilities enabled, global timezones, multi-interviewer panels, custom templates, automated reminders, unlimited quota)
INSERT INTO billing_plan_capabilities (
    plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
) VALUES
    (9, 'interview.scheduling.conflict_detection', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.scheduling.custom_timezones', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.scheduling.multi_interviewer', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.communication.custom_templates', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.communication.automated_reminders', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (9, 'interview.scheduling.monthly_scheduled_limit', 'NUMERIC_LIMIT', true, 999999, true, '{"defaultLimit":999999}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
    value_type = EXCLUDED.value_type,
    boolean_value = EXCLUDED.boolean_value,
    numeric_limit = EXCLUDED.numeric_limit,
    is_included = EXCLUDED.is_included,
    config_json = EXCLUDED.config_json,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP;

