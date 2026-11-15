-- =========================================================================
-- HIRRAPP MODULE 103 — SUPPORT AUDIT SERVICE, SENSITIVE ACCESS MONITORING & EVIDENCE INTEGRITY
-- Phase 21: Security, Privacy & Compliance (Module 3 of Phase 21, Module 103 of 120)
-- Database Migration: V295_17__support_audit_sensitive_access_evidence_integrity.sql
-- =========================================================================

-- 1. Support Audit Platform Events Table (Immutable append-only with hash-chaining)
CREATE TABLE IF NOT EXISTS support_audit_platform_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    event_category VARCHAR(64) NOT NULL,
    actor_type VARCHAR(32) NOT NULL DEFAULT 'USER',
    actor_id VARCHAR(64),
    actor_email VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    target_resource_type VARCHAR(64) NOT NULL,
    target_resource_id VARCHAR(255) NOT NULL,
    action VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    reason TEXT,
    request_correlation_id VARCHAR(128),
    source_ip VARCHAR(64),
    diff_json TEXT,
    metadata_json TEXT,
    chain_partition_key VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    chain_sequence BIGINT NOT NULL DEFAULT 1,
    previous_record_hash VARCHAR(64) NOT NULL,
    integrity_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sape_event_id ON support_audit_platform_events(event_id);
CREATE INDEX IF NOT EXISTS idx_sape_category_created ON support_audit_platform_events(event_category, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sape_actor_created ON support_audit_platform_events(actor_email, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sape_target ON support_audit_platform_events(target_resource_type, target_resource_id);
CREATE INDEX IF NOT EXISTS idx_sape_company_scope ON support_audit_platform_events(company_scope, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sape_chain ON support_audit_platform_events(chain_partition_key, chain_sequence);
CREATE INDEX IF NOT EXISTS idx_sape_correlation ON support_audit_platform_events(request_correlation_id);

-- 2. Support Audit Suspicious Alerts Table
CREATE TABLE IF NOT EXISTS support_audit_suspicious_alerts (
    id BIGSERIAL PRIMARY KEY,
    alert_id VARCHAR(64) NOT NULL UNIQUE,
    rule_id VARCHAR(64) NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    actor_email VARCHAR(255) NOT NULL,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    triggering_event_ids TEXT,
    detection_details TEXT,
    assigned_investigator VARCHAR(255),
    resolution_summary TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_sasa_alert_id ON support_audit_suspicious_alerts(alert_id);
CREATE INDEX IF NOT EXISTS idx_sasa_status ON support_audit_suspicious_alerts(status);
CREATE INDEX IF NOT EXISTS idx_sasa_severity ON support_audit_suspicious_alerts(severity);
CREATE INDEX IF NOT EXISTS idx_sasa_company_scope ON support_audit_suspicious_alerts(company_scope);
CREATE INDEX IF NOT EXISTS idx_sasa_actor ON support_audit_suspicious_alerts(actor_email, created_at DESC);

-- 3. Support Audit Integrity Runs Table
CREATE TABLE IF NOT EXISTS support_audit_integrity_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL UNIQUE,
    partition_key VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    start_sequence BIGINT NOT NULL DEFAULT 1,
    end_sequence BIGINT NOT NULL DEFAULT 1,
    records_checked BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED',
    mismatched_event_id VARCHAR(64),
    mismatch_details TEXT,
    verified_by VARCHAR(255) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_sair_run_id ON support_audit_integrity_runs(run_id);
CREATE INDEX IF NOT EXISTS idx_sair_partition ON support_audit_integrity_runs(partition_key, started_at DESC);
CREATE INDEX IF NOT EXISTS idx_sair_status ON support_audit_integrity_runs(status);

-- 4. Support Audit Detection Rules Table
CREATE TABLE IF NOT EXISTS support_audit_detection_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(64) NOT NULL UNIQUE,
    rule_name VARCHAR(128) NOT NULL,
    rule_category VARCHAR(64) NOT NULL,
    threshold INTEGER NOT NULL DEFAULT 5,
    window_minutes INTEGER NOT NULL DEFAULT 15,
    applicable_events VARCHAR(255) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sadr_rule_id ON support_audit_detection_rules(rule_id);
CREATE INDEX IF NOT EXISTS idx_sadr_category ON support_audit_detection_rules(rule_category);

-- 5. Baseline Detection Rules Seed
INSERT INTO support_audit_detection_rules (
    rule_id, rule_name, rule_category, threshold, window_minutes, applicable_events, severity, is_enabled, created_at, updated_at
) VALUES 
('RULE-DENIED-SPIKE', 'Rapid Denied Access Spike', 'AUTHORIZATION', 5, 15, 'ACCESS_DENIED,AUTHENTICATION_FAILED', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('RULE-BULK-EXPORT', 'High-Volume Data Export Generation', 'DATA_EXPORT', 3, 60, 'EXPORT_REQUEST_CREATED,EXPORT_FILE_DOWNLOADED', 'MEDIUM', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('RULE-CROSS-TENANT', 'Multiple Cross-Tenant Access Attempts', 'AUTHORIZATION', 3, 30, 'CROSS_TENANT_ACCESS_BLOCKED,ACCESS_DENIED', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('RULE-AUDIT-INSPECTION', 'Repeated Unauthorized Audit Inspection Attempts', 'AUDIT_ACCESS', 3, 15, 'AUDIT_ACCESS_DENIED,UNAUTHORIZED_INTEGRITY_CHECK', 'CRITICAL', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('RULE-INTEGRITY-TAMPER', 'Cryptographic Hash Chain Tamper Alert', 'INTEGRITY_VERIFICATION', 1, 1440, 'TAMPER_DETECTED,HASH_CHAIN_MISMATCH', 'CRITICAL', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (rule_id) DO NOTHING;

