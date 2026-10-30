-- V106_1__recruitment_audit_privacy_retention_and_governance.sql
-- Module 33: Recruitment Audit Trail, Privacy, Retention & Data Governance

-- 1. Recruitment Audit Logs (Tamper-Resistant, Append-Only)
CREATE TABLE IF NOT EXISTS recruitment_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_ref VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    actor_type VARCHAR(32) NOT NULL,
    actor_id BIGINT,
    actor_email VARCHAR(120) NOT NULL,
    service_identity VARCHAR(64),
    tenant_id BIGINT NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id BIGINT NOT NULL,
    action VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    data_classification VARCHAR(32) NOT NULL DEFAULT 'INTERNAL',
    details VARCHAR(1000),
    sanitized_metadata TEXT,
    ip_address VARCHAR(45),
    correlation_id VARCHAR(64),
    trace_id VARCHAR(64),
    integrity_hash VARCHAR(64),
    previous_hash VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_rec_audit_tenant_time
    ON recruitment_audit_logs (tenant_id, timestamp);

CREATE INDEX IF NOT EXISTS idx_rec_audit_resource
    ON recruitment_audit_logs (resource_type, resource_id);

CREATE INDEX IF NOT EXISTS idx_rec_audit_event_type
    ON recruitment_audit_logs (event_type, timestamp);

CREATE INDEX IF NOT EXISTS idx_rec_audit_correlation
    ON recruitment_audit_logs (correlation_id);


-- 2. Candidate Privacy Requests (DSAR / GDPR / CCPA Workflows)
CREATE TABLE IF NOT EXISTS recruitment_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    request_ref VARCHAR(64) NOT NULL UNIQUE,
    candidate_id BIGINT NOT NULL,
    candidate_email VARCHAR(120) NOT NULL,
    tenant_id BIGINT,
    request_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    rejection_reason VARCHAR(500),
    legal_hold_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    export_file_url VARCHAR(255),
    export_expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_rec_privacy_candidate
    ON recruitment_privacy_requests (candidate_id, status);

CREATE INDEX IF NOT EXISTS idx_rec_privacy_status_time
    ON recruitment_privacy_requests (status, created_at);


-- 3. Recruitment Retention Policies
CREATE TABLE IF NOT EXISTS recruitment_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    data_category VARCHAR(64) NOT NULL UNIQUE,
    retention_duration_days INTEGER NOT NULL,
    action VARCHAR(32) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

-- Seed Baseline Default Retention Policies
INSERT INTO recruitment_retention_policies (data_category, retention_duration_days, action, is_active)
VALUES 
    ('RECRUITMENT_AUDIT_LOGS', 1095, 'ARCHIVE', TRUE),
    ('UNSUCCESSFUL_APPLICATIONS', 730, 'ANONYMIZE', TRUE),
    ('TEMPORARY_EXPORTS', 7, 'HARD_DELETE_TEMPORARY', TRUE),
    ('CANDIDATE_COMMUNICATIONS', 365, 'ANONYMIZE', TRUE)
ON CONFLICT (data_category) DO NOTHING;


-- 4. Recruitment Legal Holds (Litigation & Regulatory Holds)
CREATE TABLE IF NOT EXISTS recruitment_legal_holds (
    id BIGSERIAL PRIMARY KEY,
    hold_ref VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    reason_code VARCHAR(64) NOT NULL,
    scope_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    placed_by_email VARCHAR(120) NOT NULL,
    released_by_email VARCHAR(120),
    placed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    released_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_rec_legal_hold_target
    ON recruitment_legal_holds (scope_type, target_id, status);

