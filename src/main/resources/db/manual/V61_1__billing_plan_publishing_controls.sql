-- ============================================================
-- HIRRAPP - MODULE 52: BILLING CONFIGURATION & CONTROLLED PLAN PUBLISHING
-- V61_1: Plan version publication controls, approvals, and scheduling
-- ============================================================

ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS approved_by VARCHAR(100);
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(500);
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS scheduled_publish_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS scheduled_job_id VARCHAR(128);

CREATE INDEX IF NOT EXISTS idx_plan_version_scheduled ON billing_plan_versions (status, scheduled_publish_at);
