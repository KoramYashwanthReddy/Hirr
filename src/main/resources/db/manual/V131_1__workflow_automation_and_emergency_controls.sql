-- ======================================================================================
-- V131_1__workflow_automation_and_emergency_controls.sql
-- HirrApp Module 33: Automation & Workflow Service, Rule Builder, Dry Runs & Emergency Controls
-- ======================================================================================

-- 1. Extend automation_rules with enterprise governance & lifecycle columns
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS lifecycle_status VARCHAR(50) DEFAULT 'DRAFT';
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approved_by VARCHAR(100);
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP;
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS published_at TIMESTAMP;
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(1000);

-- Synchronize legacy status with lifecycle status
UPDATE automation_rules SET lifecycle_status = 'PUBLISHED' WHERE status = 'ACTIVE' AND lifecycle_status IS NULL;
UPDATE automation_rules SET lifecycle_status = 'PAUSED' WHERE status = 'PAUSED' AND lifecycle_status IS NULL;
UPDATE automation_rules SET lifecycle_status = 'RETIRED' WHERE status IN ('DISABLED', 'ARCHIVED') AND lifecycle_status IS NULL;
UPDATE automation_rules SET lifecycle_status = 'DRAFT' WHERE lifecycle_status IS NULL;

CREATE INDEX IF NOT EXISTS idx_automation_rules_lifecycle ON automation_rules (lifecycle_status);

-- 2. Workflow Emergency Kill Switches
CREATE TABLE IF NOT EXISTS workflow_kill_switches (
    id BIGSERIAL PRIMARY KEY,
    control_type VARCHAR(50) NOT NULL,
    target_identifier VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    reason VARCHAR(500),
    updated_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_wf_kill_switch_type_target UNIQUE (control_type, target_identifier)
);

CREATE INDEX IF NOT EXISTS idx_wf_kill_switch_active ON workflow_kill_switches (control_type, active);

-- 3. Workflow Emergency Audit Trail
CREATE TABLE IF NOT EXISTS workflow_emergency_audits (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(60) NOT NULL,
    target_identifier VARCHAR(100) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    reason VARCHAR(500),
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_wf_emerg_audit_time ON workflow_emergency_audits (timestamp);
CREATE INDEX IF NOT EXISTS idx_wf_emerg_audit_target ON workflow_emergency_audits (target_identifier);
