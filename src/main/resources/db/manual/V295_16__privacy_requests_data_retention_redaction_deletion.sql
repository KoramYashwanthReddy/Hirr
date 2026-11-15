-- =========================================================================
-- HIRRAPP MODULE 102 — PRIVACY REQUESTS, DATA RETENTION, REDACTION & SECURE DELETION
-- Phase 21: Security, Privacy & Compliance (Module 2 of Phase 21, Module 102 of 120)
-- Database Migration: V295_16__privacy_requests_data_retention_redaction_deletion.sql
-- =========================================================================

-- 1. Support Privacy Requests Table
CREATE TABLE IF NOT EXISTS support_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    request_id VARCHAR(64) NOT NULL UNIQUE,
    requester_id VARCHAR(64) NOT NULL,
    requester_email VARCHAR(255) NOT NULL,
    subject_identifier VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    status VARCHAR(64) NOT NULL,
    company_scope VARCHAR(128) NOT NULL,
    verification_token_hash VARCHAR(128),
    is_identity_verified BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at TIMESTAMP WITH TIME ZONE,
    review_notes TEXT,
    reviewer_id VARCHAR(64),
    approved_by VARCHAR(64),
    approved_at TIMESTAMP WITH TIME ZONE,
    rejection_reason TEXT,
    discovered_records_count INTEGER NOT NULL DEFAULT 0,
    processed_records_count INTEGER NOT NULL DEFAULT 0,
    failed_records_count INTEGER NOT NULL DEFAULT 0,
    failure_details TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_spr_request_id ON support_privacy_requests(request_id);
CREATE INDEX IF NOT EXISTS idx_spr_requester_id ON support_privacy_requests(requester_id);
CREATE INDEX IF NOT EXISTS idx_spr_subject_id ON support_privacy_requests(subject_identifier);
CREATE INDEX IF NOT EXISTS idx_spr_status ON support_privacy_requests(status);
CREATE INDEX IF NOT EXISTS idx_spr_company_scope ON support_privacy_requests(company_scope);
CREATE INDEX IF NOT EXISTS idx_spr_created_at ON support_privacy_requests(created_at);

-- 2. Support Privacy Retention Policies Table
CREATE TABLE IF NOT EXISTS support_privacy_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    policy_name VARCHAR(128) NOT NULL,
    resource_category VARCHAR(64) NOT NULL,
    company_scope VARCHAR(128) NOT NULL,
    retention_duration_days INTEGER NOT NULL,
    retention_anchor VARCHAR(64) NOT NULL,
    post_retention_action VARCHAR(64) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sprp_policy_id ON support_privacy_retention_policies(policy_id);
CREATE INDEX IF NOT EXISTS idx_sprp_resource_category ON support_privacy_retention_policies(resource_category);
CREATE INDEX IF NOT EXISTS idx_sprp_company_scope ON support_privacy_retention_policies(company_scope);
CREATE INDEX IF NOT EXISTS idx_sprp_is_active ON support_privacy_retention_policies(is_active);

-- 3. Support Privacy Legal Holds Table
CREATE TABLE IF NOT EXISTS support_privacy_legal_holds (
    id BIGSERIAL PRIMARY KEY,
    hold_id VARCHAR(64) NOT NULL UNIQUE,
    hold_name VARCHAR(128) NOT NULL,
    target_resource_type VARCHAR(64) NOT NULL,
    target_identifier VARCHAR(255) NOT NULL,
    company_scope VARCHAR(128) NOT NULL,
    reason TEXT NOT NULL,
    initiator_email VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at TIMESTAMP WITH TIME ZONE,
    released_by VARCHAR(64),
    release_notes TEXT
);

CREATE INDEX IF NOT EXISTS idx_splh_hold_id ON support_privacy_legal_holds(hold_id);
CREATE INDEX IF NOT EXISTS idx_splh_target ON support_privacy_legal_holds(target_resource_type, target_identifier);
CREATE INDEX IF NOT EXISTS idx_splh_status ON support_privacy_legal_holds(status);
CREATE INDEX IF NOT EXISTS idx_splh_company_scope ON support_privacy_legal_holds(company_scope);

-- 4. Support Privacy Audit Events Table
CREATE TABLE IF NOT EXISTS support_privacy_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    request_id VARCHAR(64),
    policy_id VARCHAR(64),
    hold_id VARCHAR(64),
    event_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_email VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64) NOT NULL,
    company_scope VARCHAR(128) NOT NULL,
    action VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    details_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_spae_event_id ON support_privacy_audit_events(event_id);
CREATE INDEX IF NOT EXISTS idx_spae_request_id ON support_privacy_audit_events(request_id);
CREATE INDEX IF NOT EXISTS idx_spae_policy_id ON support_privacy_audit_events(policy_id);
CREATE INDEX IF NOT EXISTS idx_spae_hold_id ON support_privacy_audit_events(hold_id);
CREATE INDEX IF NOT EXISTS idx_spae_company_scope ON support_privacy_audit_events(company_scope);
CREATE INDEX IF NOT EXISTS idx_spae_created_at ON support_privacy_audit_events(created_at);

-- 5. Baseline Retention Policies
INSERT INTO support_privacy_retention_policies (
    policy_id, policy_name, resource_category, company_scope,
    retention_duration_days, retention_anchor, post_retention_action, is_active, version, created_at, updated_at
) VALUES 
('RET-POL-TICKETS', 'Default Resolved Tickets Retention', 'SUPPORT_TICKETS', 'GLOBAL', 730, 'CASE_CLOSURE', 'ANONYMIZE', TRUE, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('RET-POL-ATTACHMENTS', 'Support Case File Attachments Retention', 'ATTACHMENTS', 'GLOBAL', 365, 'RECORD_CREATION', 'SECURE_DELETE', TRUE, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('RET-POL-EXPORTS', 'Executive Export Retention Expiration', 'EXECUTIVE_EXPORTS', 'GLOBAL', 7, 'RECORD_CREATION', 'SECURE_DELETE', TRUE, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (policy_id) DO NOTHING;

