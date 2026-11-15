-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V295.14
-- DOMAIN: EXECUTIVE_DASHBOARDS_COMPANY_REPORTS_AUDITABLE_EXPORTS
-- MODULE: 100 - Executive Dashboards, Company-Level Reports & Auditable Data Exports
-- PHASE: 20 - Analytics & Business Intelligence (Final Module of Phase 20)
-- AUTHOR: HirrApp Enterprise Architecture & Analytics Team
-- ==============================================================================

-- 1. EXECUTIVE EXPORT REQUESTS TABLE
CREATE TABLE IF NOT EXISTS support_executive_export_requests (
    id BIGSERIAL PRIMARY KEY,
    export_id VARCHAR(64) NOT NULL UNIQUE,
    report_type VARCHAR(64) NOT NULL, -- EXECUTIVE_SUMMARY, OPERATIONAL_PERFORMANCE, SLA_AND_ESCALATION, etc.
    requested_by_id BIGINT NOT NULL,
    requested_by_email VARCHAR(128) NOT NULL,
    company_scope VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    format VARCHAR(16) NOT NULL DEFAULT 'CSV', -- CSV, JSON
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED', -- QUEUED, PROCESSING, COMPLETED, FAILED, EXPIRED, CANCELLED
    record_count BIGINT NOT NULL DEFAULT 0,
    file_size_bytes BIGINT NOT NULL DEFAULT 0,
    storage_path VARCHAR(512),
    sha256_hash VARCHAR(64),
    filter_summary TEXT,
    error_message TEXT,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_seer_export_id ON support_executive_export_requests (export_id);
CREATE INDEX IF NOT EXISTS idx_seer_requested_by ON support_executive_export_requests (requested_by_id);
CREATE INDEX IF NOT EXISTS idx_seer_company_scope ON support_executive_export_requests (company_scope);
CREATE INDEX IF NOT EXISTS idx_seer_status ON support_executive_export_requests (status);
CREATE INDEX IF NOT EXISTS idx_seer_created_at ON support_executive_export_requests (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_seer_expires_at ON support_executive_export_requests (expires_at);

-- 2. EXECUTIVE REPORT & EXPORT AUDIT EVENTS TABLE
CREATE TABLE IF NOT EXISTS support_executive_export_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    export_id VARCHAR(64),
    user_id BIGINT NOT NULL,
    user_email VARCHAR(128) NOT NULL,
    company_scope VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    action VARCHAR(32) NOT NULL, -- REPORT_VIEWED, EXPORT_REQUESTED, EXPORT_DOWNLOADED, EXPORT_EXPIRED
    report_type VARCHAR(64),
    client_ip VARCHAR(64),
    execution_duration_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_seeae_event_id ON support_executive_export_audit_events (event_id);
CREATE INDEX IF NOT EXISTS idx_seeae_export_id ON support_executive_export_audit_events (export_id);
CREATE INDEX IF NOT EXISTS idx_seeae_user_id ON support_executive_export_audit_events (user_id);
CREATE INDEX IF NOT EXISTS idx_seeae_company_scope ON support_executive_export_audit_events (company_scope);
CREATE INDEX IF NOT EXISTS idx_seeae_action ON support_executive_export_audit_events (action);
CREATE INDEX IF NOT EXISTS idx_seeae_created_at ON support_executive_export_audit_events (created_at DESC);

-- 3. BASELINE AUDIT SEED
INSERT INTO support_executive_export_audit_events (
    id, event_id, export_id, user_id, user_email, company_scope, action, report_type, client_ip, execution_duration_ms, created_at
) VALUES (
    1, 'EVT-EXEC-INIT-001', NULL, 1, 'admin@hyrrapp.com', 'GLOBAL', 'REPORT_VIEWED', 'EXECUTIVE_SUMMARY', '127.0.0.1', 8, CURRENT_TIMESTAMP
) ON CONFLICT (event_id) DO NOTHING;

