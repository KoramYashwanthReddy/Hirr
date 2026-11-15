-- V228_1: Support System Audit Baseline and Governance
-- Module 1: Comprehensive repository audit and support system architecture baseline

CREATE TABLE IF NOT EXISTS support_audit_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL UNIQUE,
    execution_status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    trigger_type VARCHAR(32) NOT NULL DEFAULT 'SYSTEM_BASELINE',
    triggered_by VARCHAR(150) NOT NULL,
    scope VARCHAR(255) NOT NULL,
    total_components INTEGER NOT NULL DEFAULT 0,
    total_checks INTEGER NOT NULL DEFAULT 0,
    completed_checks INTEGER NOT NULL DEFAULT 0,
    failed_checks INTEGER NOT NULL DEFAULT 0,
    unverified_checks INTEGER NOT NULL DEFAULT 0,
    total_findings INTEGER NOT NULL DEFAULT 0,
    critical_findings INTEGER NOT NULL DEFAULT 0,
    high_findings INTEGER NOT NULL DEFAULT 0,
    medium_findings INTEGER NOT NULL DEFAULT 0,
    low_findings INTEGER NOT NULL DEFAULT 0,
    informational_findings INTEGER NOT NULL DEFAULT 0,
    backend_build_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED_PASS',
    backend_test_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED_PASS',
    frontend_validation_status VARCHAR(32) NOT NULL DEFAULT 'PARTIALLY_VERIFIED',
    database_verification_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED_PASS',
    security_verification_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED_PASS',
    infrastructure_status VARCHAR(32) NOT NULL DEFAULT 'PARTIALLY_VERIFIED',
    summary_notes TEXT,
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sar_run_id ON support_audit_runs (run_id);
CREATE INDEX IF NOT EXISTS idx_sar_status ON support_audit_runs (execution_status);
CREATE INDEX IF NOT EXISTS idx_sar_started_at ON support_audit_runs (started_at DESC);

CREATE TABLE IF NOT EXISTS support_audit_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_id VARCHAR(64) NOT NULL UNIQUE,
    audit_run_id VARCHAR(64) NOT NULL REFERENCES support_audit_runs(run_id) ON DELETE CASCADE,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL,
    verification_status VARCHAR(32) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    explanation TEXT NOT NULL,
    evidence_references TEXT NOT NULL,
    affected_component VARCHAR(200) NOT NULL,
    recommended_action TEXT NOT NULL,
    resolution_status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    detection_timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_saf_finding_id ON support_audit_findings (finding_id);
CREATE INDEX IF NOT EXISTS idx_saf_run_id ON support_audit_findings (audit_run_id);
CREATE INDEX IF NOT EXISTS idx_saf_severity ON support_audit_findings (severity);
CREATE INDEX IF NOT EXISTS idx_saf_category ON support_audit_findings (category);
CREATE INDEX IF NOT EXISTS idx_saf_status ON support_audit_findings (verification_status);

