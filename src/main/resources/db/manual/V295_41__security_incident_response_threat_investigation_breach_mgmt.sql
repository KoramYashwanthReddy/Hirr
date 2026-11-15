-- =============================================================================
-- Module 127 — Security Incident Response, Threat Investigation & Breach Management
-- Phase 26 — Continuous Compliance, Automated Auditing & Enterprise Governance
-- Flyway Database Migration: V295_41
-- =============================================================================

-- 1. Security Incidents
CREATE TABLE IF NOT EXISTS app_security_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_reference VARCHAR(64) UNIQUE NOT NULL,
    title VARCHAR(256) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'SEV-3',
    confidence_level VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    detection_source VARCHAR(64) NOT NULL,
    detection_fingerprint VARCHAR(128),
    occurrence_count INT NOT NULL DEFAULT 1,
    company_id BIGINT,
    reported_by VARCHAR(128) NOT NULL,
    assigned_owner VARCHAR(128),
    incident_response_team VARCHAR(128),
    affected_services VARCHAR(512),
    affected_tenants VARCHAR(512),
    affected_data_categories VARCHAR(512),
    containment_status VARCHAR(32) NOT NULL DEFAULT 'NONE',
    remediation_status VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED',
    breach_status VARCHAR(32) NOT NULL DEFAULT 'NOT_ASSESSED',
    resolution_summary TEXT,
    closure_reason TEXT,
    closed_at TIMESTAMPTZ,
    closed_by VARCHAR(128),
    post_incident_review_status VARCHAR(32) NOT NULL DEFAULT 'NOT_REQUIRED',
    first_observed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_observed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_sec_inc_ref ON app_security_incidents(incident_reference);
CREATE INDEX IF NOT EXISTS idx_app_sec_inc_status ON app_security_incidents(status);
CREATE INDEX IF NOT EXISTS idx_app_sec_inc_sev ON app_security_incidents(severity);
CREATE INDEX IF NOT EXISTS idx_app_sec_inc_cat ON app_security_incidents(category);
CREATE INDEX IF NOT EXISTS idx_app_sec_inc_company ON app_security_incidents(company_id);
CREATE INDEX IF NOT EXISTS idx_app_sec_inc_fp ON app_security_incidents(detection_fingerprint);

-- 2. Security Events (Normalized Ingestion)
CREATE TABLE IF NOT EXISTS app_security_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    event_timestamp TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    source_component VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    actor_id BIGINT,
    actor_email VARCHAR(128),
    actor_role VARCHAR(64),
    company_id BIGINT,
    resource_type VARCHAR(64),
    resource_id VARCHAR(128),
    detection_fingerprint VARCHAR(128) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'DETECTED',
    sanitized_metadata_json TEXT,
    processed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_sec_ev_type ON app_security_events(event_type);
CREATE INDEX IF NOT EXISTS idx_app_sec_ev_fp ON app_security_events(detection_fingerprint);
CREATE INDEX IF NOT EXISTS idx_app_sec_ev_company ON app_security_events(company_id);

-- 3. Incident Event Links
CREATE TABLE IF NOT EXISTS app_incident_event_links (
    id BIGSERIAL PRIMARY KEY,
    incident_reference VARCHAR(64) NOT NULL,
    event_id VARCHAR(64) NOT NULL,
    correlation_score DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    linked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_inc_ev_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_link_ref ON app_incident_event_links(incident_reference);
CREATE INDEX IF NOT EXISTS idx_app_inc_link_ev ON app_incident_event_links(event_id);

-- 4. Incident Timeline Entries
CREATE TABLE IF NOT EXISTS app_incident_timeline_entries (
    id BIGSERIAL PRIMARY KEY,
    incident_reference VARCHAR(64) NOT NULL,
    entry_type VARCHAR(64) NOT NULL,
    title VARCHAR(256) NOT NULL,
    description TEXT,
    actor VARCHAR(128) NOT NULL,
    actor_role VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_inc_timeline_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_timeline_ref ON app_incident_timeline_entries(incident_reference);

-- 5. Incident Notes
CREATE TABLE IF NOT EXISTS app_incident_notes (
    id BIGSERIAL PRIMARY KEY,
    note_id VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) NOT NULL,
    note_category VARCHAR(64) NOT NULL DEFAULT 'OBSERVATION',
    content TEXT NOT NULL,
    author VARCHAR(128) NOT NULL,
    author_role VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_inc_notes_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_notes_ref ON app_incident_notes(incident_reference);

-- 6. Incident Evidence
CREATE TABLE IF NOT EXISTS app_incident_evidence (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) NOT NULL,
    evidence_type VARCHAR(64) NOT NULL,
    source VARCHAR(128) NOT NULL,
    description TEXT,
    sha256_digest VARCHAR(64) NOT NULL,
    storage_reference VARCHAR(512) NOT NULL,
    sensitivity_classification VARCHAR(32) NOT NULL DEFAULT 'RESTRICTED',
    integrity_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED',
    collected_by VARCHAR(128) NOT NULL,
    collected_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_inc_evidence_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_evidence_ref ON app_incident_evidence(incident_reference);

-- 7. Containment Actions
CREATE TABLE IF NOT EXISTS app_incident_containment_actions (
    id BIGSERIAL PRIMARY KEY,
    action_id VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_identifier VARCHAR(256) NOT NULL,
    company_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    reason TEXT NOT NULL,
    expected_impact TEXT,
    execution_outcome TEXT,
    executed_by VARCHAR(128) NOT NULL,
    executed_at TIMESTAMPTZ,
    reversed BOOLEAN NOT NULL DEFAULT FALSE,
    reversed_at TIMESTAMPTZ,
    reversed_by VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_inc_containment_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_containment_ref ON app_incident_containment_actions(incident_reference);

-- 8. Remediation Tasks
CREATE TABLE IF NOT EXISTS app_incident_remediation_tasks (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) NOT NULL,
    title VARCHAR(256) NOT NULL,
    description TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    assigned_owner VARCHAR(128),
    verification_evidence TEXT,
    created_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    CONSTRAINT fk_app_inc_remediation_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_remediation_ref ON app_incident_remediation_tasks(incident_reference);

-- 9. Breach Assessments
CREATE TABLE IF NOT EXISTS app_incident_breach_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) UNIQUE NOT NULL,
    breach_status VARCHAR(32) NOT NULL DEFAULT 'BREACH_SUSPECTED',
    affected_data_categories TEXT,
    estimated_accounts_affected INT DEFAULT 0,
    affected_tenant_ids TEXT,
    exposure_mechanism TEXT,
    exfiltration_confirmed BOOLEAN DEFAULT FALSE,
    potential_consequences TEXT,
    assessed_by VARCHAR(128) NOT NULL,
    assessment_timestamp TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    mitigating_controls TEXT,
    notification_review_required BOOLEAN DEFAULT TRUE,
    CONSTRAINT fk_app_inc_breach_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_breach_ref ON app_incident_breach_assessments(incident_reference);

-- 10. Incident Notifications
CREATE TABLE IF NOT EXISTS app_incident_notifications (
    id BIGSERIAL PRIMARY KEY,
    notification_id VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) NOT NULL,
    decision_type VARCHAR(64) NOT NULL,
    rationale TEXT NOT NULL,
    recipient_category VARCHAR(64) NOT NULL,
    approval_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL',
    decision_owner VARCHAR(128) NOT NULL,
    approved_by VARCHAR(128),
    approved_at TIMESTAMPTZ,
    delivery_channel VARCHAR(64) DEFAULT 'INTERNAL_CONSOLE',
    delivery_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_inc_notif_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_notif_ref ON app_incident_notifications(incident_reference);

-- 11. Post Incident Reviews
CREATE TABLE IF NOT EXISTS app_incident_post_reviews (
    id BIGSERIAL PRIMARY KEY,
    review_id VARCHAR(64) UNIQUE NOT NULL,
    incident_reference VARCHAR(64) UNIQUE NOT NULL,
    root_cause_analysis TEXT NOT NULL,
    detection_effectiveness TEXT,
    response_effectiveness TEXT,
    preventive_actions TEXT,
    lessons_learned TEXT,
    lead_reviewer VARCHAR(128) NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_inc_post_ref FOREIGN KEY (incident_reference) REFERENCES app_security_incidents(incident_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_inc_post_ref ON app_incident_post_reviews(incident_reference);

-- Baseline Seed Data for Seed Incidents & Events
INSERT INTO app_security_incidents (
    incident_reference, title, description, category, severity, confidence_level, status,
    detection_source, detection_fingerprint, occurrence_count, company_id, reported_by,
    assigned_owner, incident_response_team, affected_services, affected_tenants,
    affected_data_categories, containment_status, remediation_status, breach_status
) VALUES (
    'SEC-INC-2026-0001',
    'High-Frequency Distributed Authentication Attack',
    'Burst of credential spraying detected against administrator accounts across multiple tenant endpoints.',
    'AUTHENTICATION_ATTACK',
    'SEV-1',
    'CONFIRMED',
    'INVESTIGATING',
    'AUTH_DETECTOR',
    'fp_auth_spray_202611_admin',
    42,
    NULL,
    'SYSTEM_AUTH_GUARD',
    'sec-lead@hyrrapp.io',
    'PLATFORM_SEC_OPS',
    'AuthService, GatewayService',
    'GLOBAL',
    'CREDENTIALS',
    'PLANNED',
    'IN_PROGRESS',
    'NOT_ASSESSED'
) ON CONFLICT (incident_reference) DO NOTHING;

INSERT INTO app_incident_timeline_entries (
    incident_reference, entry_type, title, description, actor, actor_role
) VALUES (
    'SEC-INC-2026-0001',
    'INTAKE',
    'Incident Ingested from Auth Detector',
    'Automated detector triggered after 42 failed authentication attempts within 300 seconds.',
    'SYSTEM',
    'SYSTEM'
) ON CONFLICT DO NOTHING;

INSERT INTO app_incident_timeline_entries (
    incident_reference, entry_type, title, description, actor, actor_role
) VALUES (
    'SEC-INC-2026-0001',
    'TRIAGE',
    'Incident Triaged to SEV-1',
    'Confirmed credential spray targeted at platform administrator accounts. Severity raised to SEV-1.',
    'sec-lead@hyrrapp.io',
    'ROLE_SUPPORT_ADMIN'
) ON CONFLICT DO NOTHING;

