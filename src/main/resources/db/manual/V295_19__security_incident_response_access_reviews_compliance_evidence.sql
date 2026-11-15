-- =============================================================================
-- Module 105 — Security Incident Response, Access Reviews & Compliance Evidence Management
-- Phase 21 — Security, Privacy & Compliance
-- Flyway Database Migration: V295_19
-- =============================================================================

-- 1. Security Incidents
CREATE TABLE IF NOT EXISTS support_security_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_reference VARCHAR(64) UNIQUE NOT NULL,
    title VARCHAR(256) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL,
    priority VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    detection_source VARCHAR(64) NOT NULL,
    detection_timestamp TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reported_by VARCHAR(128) NOT NULL,
    assigned_investigator VARCHAR(128),
    incident_owner VARCHAR(128),
    affected_systems VARCHAR(512),
    affected_resources VARCHAR(512),
    company_id BIGINT,
    impact_assessment TEXT,
    root_cause_summary TEXT,
    resolution_summary TEXT,
    false_positive_reason TEXT,
    related_audit_event_id VARCHAR(64),
    closed_at TIMESTAMPTZ,
    closed_by VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_inc_ref ON support_security_incidents(incident_reference);
CREATE INDEX IF NOT EXISTS idx_sec_inc_cat ON support_security_incidents(category);
CREATE INDEX IF NOT EXISTS idx_sec_inc_sev ON support_security_incidents(severity);
CREATE INDEX IF NOT EXISTS idx_sec_inc_status ON support_security_incidents(status);
CREATE INDEX IF NOT EXISTS idx_sec_inc_company ON support_security_incidents(company_id);
CREATE INDEX IF NOT EXISTS idx_sec_inc_created ON support_security_incidents(created_at);

-- 2. Incident Timeline Events
CREATE TABLE IF NOT EXISTS support_security_incident_events (
    id BIGSERIAL PRIMARY KEY,
    incident_reference VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    previous_value VARCHAR(128),
    new_value VARCHAR(128),
    actor VARCHAR(128) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_inc_evt_ref ON support_security_incident_events(incident_reference);

-- 3. Investigation Notes
CREATE TABLE IF NOT EXISTS support_security_incident_notes (
    id BIGSERIAL PRIMARY KEY,
    incident_reference VARCHAR(64) NOT NULL,
    author VARCHAR(128) NOT NULL,
    note_category VARCHAR(64) NOT NULL DEFAULT 'INVESTIGATION',
    content TEXT NOT NULL,
    is_restricted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_inc_notes_ref ON support_security_incident_notes(incident_reference);

-- 4. Containment and Remediation Actions
CREATE TABLE IF NOT EXISTS support_security_incident_actions (
    id BIGSERIAL PRIMARY KEY,
    action_reference VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    target_resource VARCHAR(256) NOT NULL,
    requested_by VARCHAR(128) NOT NULL,
    execution_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    execution_result TEXT,
    executed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_inc_act_ref ON support_security_incident_actions(incident_reference);

-- 5. Access Review Campaigns
CREATE TABLE IF NOT EXISTS support_security_access_review_campaigns (
    id BIGSERIAL PRIMARY KEY,
    campaign_id VARCHAR(64) UNIQUE NOT NULL,
    name VARCHAR(256) NOT NULL,
    description TEXT,
    scope_type VARCHAR(64) NOT NULL,
    company_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    campaign_owner VARCHAR(128) NOT NULL,
    start_date TIMESTAMPTZ NOT NULL,
    due_date TIMESTAMPTZ NOT NULL,
    total_items INT NOT NULL DEFAULT 0,
    reviewed_items INT NOT NULL DEFAULT 0,
    approved_items INT NOT NULL DEFAULT 0,
    revoked_items INT NOT NULL DEFAULT 0,
    remediation_pending_items INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_arc_id ON support_security_access_review_campaigns(campaign_id);
CREATE INDEX IF NOT EXISTS idx_sec_arc_scope ON support_security_access_review_campaigns(scope_type);
CREATE INDEX IF NOT EXISTS idx_sec_arc_status ON support_security_access_review_campaigns(status);
CREATE INDEX IF NOT EXISTS idx_sec_arc_company ON support_security_access_review_campaigns(company_id);

-- 6. Access Review Items
CREATE TABLE IF NOT EXISTS support_security_access_review_items (
    id BIGSERIAL PRIMARY KEY,
    item_id VARCHAR(64) UNIQUE NOT NULL,
    campaign_id VARCHAR(64) NOT NULL,
    subject_type VARCHAR(64) NOT NULL,
    subject_identifier VARCHAR(128) NOT NULL,
    subject_display_name VARCHAR(128) NOT NULL,
    company_id BIGINT,
    assigned_role VARCHAR(64) NOT NULL,
    effective_permissions VARCHAR(512),
    assigned_reviewer VARCHAR(128) NOT NULL,
    decision VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    decision_rationale TEXT,
    decided_at TIMESTAMPTZ,
    decided_by VARCHAR(128),
    remediation_status VARCHAR(32) NOT NULL DEFAULT 'NOT_REQUIRED',
    remediation_notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_ari_id ON support_security_access_review_items(item_id);
CREATE INDEX IF NOT EXISTS idx_sec_ari_camp ON support_security_access_review_items(campaign_id);
CREATE INDEX IF NOT EXISTS idx_sec_ari_sub ON support_security_access_review_items(subject_identifier);
CREATE INDEX IF NOT EXISTS idx_sec_ari_rev ON support_security_access_review_items(assigned_reviewer);
CREATE INDEX IF NOT EXISTS idx_sec_ari_dec ON support_security_access_review_items(decision);

-- 7. Compliance Evidence
CREATE TABLE IF NOT EXISTS support_security_compliance_evidence (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(64) UNIQUE NOT NULL,
    title VARCHAR(256) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    control_id VARCHAR(64) NOT NULL,
    related_incident_reference VARCHAR(64),
    related_campaign_id VARCHAR(64),
    source_type VARCHAR(64) NOT NULL,
    source_record_id VARCHAR(128),
    storage_path_or_uri VARCHAR(512),
    file_name VARCHAR(256),
    mime_type VARCHAR(64) DEFAULT 'application/json',
    file_size_bytes BIGINT DEFAULT 0,
    sha256_checksum VARCHAR(64) NOT NULL,
    classification VARCHAR(32) NOT NULL DEFAULT 'INTERNAL',
    verification_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    verified_at TIMESTAMPTZ,
    verified_by VARCHAR(128),
    review_rationale TEXT,
    collected_by VARCHAR(128) NOT NULL,
    collected_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ,
    company_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_evd_id ON support_security_compliance_evidence(evidence_id);
CREATE INDEX IF NOT EXISTS idx_sec_evd_ctrl ON support_security_compliance_evidence(control_id);
CREATE INDEX IF NOT EXISTS idx_sec_evd_cat ON support_security_compliance_evidence(category);
CREATE INDEX IF NOT EXISTS idx_sec_evd_status ON support_security_compliance_evidence(verification_status);
CREATE INDEX IF NOT EXISTS idx_sec_evd_company ON support_security_compliance_evidence(company_id);

-- Seed Baseline Seed Evidence & Campaign for Audit Readiness
INSERT INTO support_security_compliance_evidence (
    evidence_id, title, description, category, control_id, source_type, source_record_id, 
    sha256_checksum, classification, verification_status, collected_by
) VALUES 
    ('EVD-2026-CTRL-AC-01', 'Baseline Global Privileged Role Audit Snapshot', 'Initial capture of SUPER_ADMIN and ADMIN role assignments', 'ACCESS_CONTROL', 'CTRL-AC-01', 'SYSTEM_GENERATED', 'SNAPSHOT-2026-INIT', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'CONFIDENTIAL', 'VERIFIED', 'SECURITY_SYSTEM'),
    ('EVD-2026-CTRL-SC-01', 'AES-256-GCM Master Key Rotation Verification', 'Cryptographic verification of master key key-aes-gcm-2026-v1', 'CRYPTOGRAPHY_KEYS', 'CTRL-SC-01', 'CONFIG_AUDIT', 'ROT-INIT-01', '5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8', 'INTERNAL', 'VERIFIED', 'SECURITY_SYSTEM')
ON CONFLICT (evidence_id) DO NOTHING;

