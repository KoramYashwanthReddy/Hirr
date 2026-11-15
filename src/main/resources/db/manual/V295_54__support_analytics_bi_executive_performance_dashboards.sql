-- =============================================================================
-- MODULE 140: SUPPORT ANALYTICS, BUSINESS INTELLIGENCE & EXECUTIVE PERFORMANCE DASHBOARDS
-- Migration: V295_54__support_analytics_bi_executive_performance_dashboards.sql
-- =============================================================================

CREATE TABLE IF NOT EXISTS app_support_bi_export_jobs (
    id BIGSERIAL PRIMARY KEY,
    export_job_id VARCHAR(64) NOT NULL UNIQUE,
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    company_scope VARCHAR(128) NOT NULL,
    dashboard_role VARCHAR(64) NOT NULL,
    report_type VARCHAR(64) NOT NULL,
    export_format VARCHAR(32) NOT NULL,
    requested_by_user_id BIGINT NOT NULL,
    requested_by_email VARCHAR(256) NOT NULL,
    filter_criteria_json TEXT NOT NULL,
    row_count INTEGER NOT NULL DEFAULT 0,
    sha256_checksum VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    sanitized_formula_cells INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_support_bi_export_company_created
    ON app_support_bi_export_jobs (company_scope, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_support_bi_export_requester
    ON app_support_bi_export_jobs (requested_by_user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS app_support_bi_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    dashboard_role VARCHAR(64) NOT NULL,
    company_scope VARCHAR(128) NOT NULL,
    actor_user_id BIGINT,
    actor_email VARCHAR(256),
    filter_summary VARCHAR(512),
    outcome VARCHAR(32) NOT NULL,
    details VARCHAR(1024),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_support_bi_audit_company_created
    ON app_support_bi_audit_ledger (company_scope, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_support_bi_audit_event_type
    ON app_support_bi_audit_ledger (event_type, created_at DESC);

