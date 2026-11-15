-- =========================================================================
-- Migration: V295_9__automation_monitoring_execution_history_and_failure_investigation.sql
-- Module 95: Automation Monitoring, Execution History & Failure Investigation
-- Phase 19: Automation, Notifications & Integrations
-- =========================================================================

CREATE TABLE IF NOT EXISTS support_automation_investigations (
    investigation_id VARCHAR(64) PRIMARY KEY,
    source_module VARCHAR(32) NOT NULL, -- WORKFLOW_AUTOMATION, BACKGROUND_JOB, NOTIFICATION_DELIVERY, WEBHOOK_DELIVERY
    source_record_id VARCHAR(64) NOT NULL,
    correlation_id VARCHAR(128),
    status VARCHAR(32) NOT NULL, -- OPEN, INVESTIGATING, MITIGATION_IN_PROGRESS, RESOLVED, CLOSED, REOPENED
    severity VARCHAR(32) NOT NULL, -- LOW, MEDIUM, HIGH, CRITICAL
    failure_category VARCHAR(64) NOT NULL, -- VALIDATION_FAILURE, TIMEOUT, REMOTE_SERVICE_FAILURE, RATE_LIMITED, etc.
    observed_symptoms TEXT,
    suspected_cause TEXT,
    confirmed_root_cause TEXT,
    remediation_summary TEXT,
    resolution_summary TEXT,
    assigned_investigator VARCHAR(100),
    opened_by VARCHAR(100) NOT NULL,
    resolved_by VARCHAR(100),
    related_ticket_reference VARCHAR(64),
    related_incident_reference VARCHAR(64),
    tenant_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_sai_source_record ON support_automation_investigations (source_module, source_record_id);
CREATE INDEX IF NOT EXISTS idx_sai_correlation_id ON support_automation_investigations (correlation_id);
CREATE INDEX IF NOT EXISTS idx_sai_status ON support_automation_investigations (status);
CREATE INDEX IF NOT EXISTS idx_sai_failure_cat ON support_automation_investigations (failure_category);
CREATE INDEX IF NOT EXISTS idx_sai_tenant_id ON support_automation_investigations (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sai_created_at ON support_automation_investigations (created_at DESC);

CREATE TABLE IF NOT EXISTS support_investigation_notes (
    note_id VARCHAR(64) PRIMARY KEY,
    investigation_id VARCHAR(64) NOT NULL REFERENCES support_automation_investigations (investigation_id) ON DELETE CASCADE,
    author VARCHAR(100) NOT NULL,
    note_type VARCHAR(32) NOT NULL DEFAULT 'NOTE', -- NOTE, DIAGNOSTIC_FINDING, ROOT_CAUSE, MITIGATION, STATUS_CHANGE
    content TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sin_inv_id ON support_investigation_notes (investigation_id, created_at ASC);

CREATE TABLE IF NOT EXISTS support_investigation_audit_events (
    audit_id VARCHAR(64) PRIMARY KEY,
    investigation_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL, -- CREATE_INVESTIGATION, ASSIGN_INVESTIGATOR, ADD_NOTE, UPDATE_ROOT_CAUSE, RESOLVE_INVESTIGATION, REOPEN_INVESTIGATION, RECOVERY_DELEGATED
    performed_by VARCHAR(100) NOT NULL,
    details TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_siae_inv_id ON support_investigation_audit_events (investigation_id, created_at DESC);

-- Baseline Seed Investigation for Testing / Default View
INSERT INTO support_automation_investigations (
    investigation_id, source_module, source_record_id, correlation_id,
    status, severity, failure_category, observed_symptoms, suspected_cause,
    opened_by, related_ticket_reference, tenant_id, created_at, updated_at
) VALUES (
    'INV-BASELINE-01', 'WEBHOOK_DELIVERY', 'DLV-DEFAULT-FAIL-01', 'CORR-INIT-SEED-95',
    'OPEN', 'HIGH', 'REMOTE_SERVICE_FAILURE',
    'Outbound partner webhook returned HTTP 503 gateway unavailable',
    'Downstream partner SIEM ingestion endpoint under maintenance',
    'system', 'TCK-8921', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
) ON CONFLICT (investigation_id) DO NOTHING;

