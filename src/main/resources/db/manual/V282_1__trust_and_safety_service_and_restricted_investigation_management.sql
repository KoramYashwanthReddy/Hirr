-- ====================================================================================
-- HirrApp Module 71: Trust and Safety Service & Restricted Investigation Management
-- Phase 15 — Trust, Safety & Confidential Investigations (Module 71 of 120)
-- Migration: V282_1
-- ====================================================================================

-- 1. Trust and Safety Investigations
CREATE TABLE IF NOT EXISTS trust_safety_investigations (
    id BIGSERIAL PRIMARY KEY,
    investigation_reference VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    initial_summary TEXT NOT NULL,
    status VARCHAR(64) NOT NULL DEFAULT 'OPEN',
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    confidentiality_level VARCHAR(64) NOT NULL DEFAULT 'CONFIDENTIAL',
    reporting_source VARCHAR(64) NOT NULL DEFAULT 'INTERNAL_DETECTION',
    assigned_investigator_id VARCHAR(64),
    assigned_investigator_name VARCHAR(255),
    assigned_team_id VARCHAR(64),
    assigned_team_name VARCHAR(255),
    assigned_at TIMESTAMP WITH TIME ZONE,
    due_date TIMESTAMP WITH TIME ZONE,
    escalated BOOLEAN NOT NULL DEFAULT FALSE,
    escalated_at TIMESTAMP WITH TIME ZONE,
    escalation_reason TEXT,
    escalated_by_id VARCHAR(64),
    escalated_to_role VARCHAR(64),
    resolution_summary TEXT,
    closure_reason VARCHAR(64),
    closed_at TIMESTAMP WITH TIME ZONE,
    closed_by_id VARCHAR(64),
    closed_by_name VARCHAR(255),
    reopened_at TIMESTAMP WITH TIME ZONE,
    reopened_by_id VARCHAR(64),
    reopened_by_name VARCHAR(255),
    reopening_reason TEXT,
    previous_closure_reason VARCHAR(64),
    previous_resolution_summary TEXT,
    has_conflict_of_interest BOOLEAN NOT NULL DEFAULT FALSE,
    conflict_details TEXT,
    conflict_override_approved BOOLEAN NOT NULL DEFAULT FALSE,
    conflict_override_by_id VARCHAR(64),
    conflict_override_by_name VARCHAR(255),
    conflict_override_reason TEXT,
    created_by_id VARCHAR(64) NOT NULL,
    created_by_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsi_reference ON trust_safety_investigations(investigation_reference);
CREATE INDEX IF NOT EXISTS idx_tsi_status ON trust_safety_investigations(status);
CREATE INDEX IF NOT EXISTS idx_tsi_severity ON trust_safety_investigations(severity);
CREATE INDEX IF NOT EXISTS idx_tsi_category ON trust_safety_investigations(category);
CREATE INDEX IF NOT EXISTS idx_tsi_confidentiality ON trust_safety_investigations(confidentiality_level);
CREATE INDEX IF NOT EXISTS idx_tsi_assigned_investigator ON trust_safety_investigations(assigned_investigator_id);
CREATE INDEX IF NOT EXISTS idx_tsi_assigned_team ON trust_safety_investigations(assigned_team_id);
CREATE INDEX IF NOT EXISTS idx_tsi_due_date ON trust_safety_investigations(due_date);
CREATE INDEX IF NOT EXISTS idx_tsi_created_at ON trust_safety_investigations(created_at);

-- 2. Investigation Assignment History
CREATE TABLE IF NOT EXISTS trust_safety_investigation_assignments (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    previous_investigator_id VARCHAR(64),
    previous_investigator_name VARCHAR(255),
    new_investigator_id VARCHAR(64),
    new_investigator_name VARCHAR(255),
    previous_team_id VARCHAR(64),
    new_team_id VARCHAR(64),
    assigned_by_id VARCHAR(64) NOT NULL,
    assigned_by_name VARCHAR(255) NOT NULL,
    assignment_reason TEXT,
    conflict_flagged BOOLEAN NOT NULL DEFAULT FALSE,
    conflict_override BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsia_investigation_id ON trust_safety_investigation_assignments(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsia_new_investigator ON trust_safety_investigation_assignments(new_investigator_id);

-- 3. Confidential Investigation Notes
CREATE TABLE IF NOT EXISTS trust_safety_investigation_notes (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    author_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    note_type VARCHAR(64) NOT NULL DEFAULT 'INTERNAL_NOTE',
    content TEXT NOT NULL,
    confidentiality_level VARCHAR(64) NOT NULL DEFAULT 'CONFIDENTIAL',
    is_immutable BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsin_investigation_id ON trust_safety_investigation_notes(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsin_author ON trust_safety_investigation_notes(author_id);
CREATE INDEX IF NOT EXISTS idx_tsin_created_at ON trust_safety_investigation_notes(created_at);

-- 4. Related Platform Entities
CREATE TABLE IF NOT EXISTS trust_safety_related_entities (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(128) NOT NULL,
    entity_name VARCHAR(255),
    relationship_role VARCHAR(64) NOT NULL DEFAULT 'SUBJECT',
    notes TEXT,
    created_by_id VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsre_investigation_id ON trust_safety_related_entities(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsre_entity_type_id ON trust_safety_related_entities(entity_type, entity_id);

-- 5. Preliminary Evidence References
CREATE TABLE IF NOT EXISTS trust_safety_evidence_references (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    evidence_type VARCHAR(64) NOT NULL DEFAULT 'SCREENSHOT',
    title VARCHAR(255) NOT NULL,
    uri_or_reference VARCHAR(1024) NOT NULL,
    description TEXT,
    hash_or_fingerprint VARCHAR(255),
    uploaded_by_id VARCHAR(64) NOT NULL,
    uploaded_by_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tser_investigation_id ON trust_safety_evidence_references(investigation_id);

-- 6. Tamper-Resistant Audit Events
CREATE TABLE IF NOT EXISTS trust_safety_audit_events (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    action_summary VARCHAR(512) NOT NULL,
    from_status VARCHAR(64),
    to_status VARCHAR(64),
    metadata_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsae_investigation_id ON trust_safety_audit_events(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsae_event_type ON trust_safety_audit_events(event_type);
CREATE INDEX IF NOT EXISTS idx_tsae_actor ON trust_safety_audit_events(actor_id);

-- 7. Seed Data (Baseline Seed Investigation)
INSERT INTO trust_safety_investigations (
    id, investigation_reference, title, category, initial_summary, status, severity, priority,
    confidentiality_level, reporting_source, assigned_investigator_id, assigned_investigator_name,
    assigned_team_id, assigned_team_name, assigned_at, due_date, created_by_id, created_by_name,
    created_at, updated_at
) VALUES (
    1,
    'TSI-2026-0001',
    'Suspicious Recruiter Account Credential Stuffing & Impersonation',
    'IDENTITY_IMPERSONATION',
    'Automated telemetry detected multiple logins from anomalous geographical regions attempting to modify company contact records.',
    'IN_INVESTIGATION',
    'HIGH',
    'HIGH',
    'CONFIDENTIAL',
    'INTERNAL_DETECTION',
    'ts-specialist-01',
    'Alex Vance (Trust & Safety Lead)',
    'ts-triage-team',
    'Tier-2 Trust & Safety Operations',
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    CURRENT_TIMESTAMP + INTERVAL '3 days',
    'system-monitor',
    'Security Telemetry Service',
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    CURRENT_TIMESTAMP - INTERVAL '2 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_investigation_assignments (
    id, investigation_id, investigation_reference, previous_investigator_id, previous_investigator_name,
    new_investigator_id, new_investigator_name, previous_team_id, new_team_id,
    assigned_by_id, assigned_by_name, assignment_reason, conflict_flagged, conflict_override, created_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    NULL,
    NULL,
    'ts-specialist-01',
    'Alex Vance (Trust & Safety Lead)',
    NULL,
    'ts-triage-team',
    'ts-manager-01',
    'Elena Rostova (T&S Manager)',
    'Initial triage and assignment for credential impersonation investigation',
    FALSE,
    FALSE,
    CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_investigation_notes (
    id, investigation_id, investigation_reference, author_id, author_name,
    note_type, content, confidentiality_level, is_immutable, created_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'ts-specialist-01',
    'Alex Vance',
    'TRIAGE_NOTE',
    'Verified anomalous IP ranges matching known compromised proxy networks. Recruiter credentials placed under temporary session revocation.',
    'CONFIDENTIAL',
    TRUE,
    CURRENT_TIMESTAMP - INTERVAL '20 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_related_entities (
    id, investigation_id, investigation_reference, entity_type, entity_id, entity_name, relationship_role, notes, created_by_id, created_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'USER',
    'usr-recruiter-992',
    'John Doe (Recruiter Profile)',
    'SUBJECT',
    'Account potentially compromised via external credential dump',
    'ts-specialist-01',
    CURRENT_TIMESTAMP - INTERVAL '20 hours'
),
(
    2,
    1,
    'TSI-2026-0001',
    'COMPANY',
    'comp-acme-corp-101',
    'Acme Technologies Inc',
    'REPORTED_ENTITY',
    'Employer company whose recruiter account was targeted',
    'ts-specialist-01',
    CURRENT_TIMESTAMP - INTERVAL '20 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_evidence_references (
    id, investigation_id, investigation_reference, evidence_type, title, uri_or_reference, description, hash_or_fingerprint, uploaded_by_id, uploaded_by_name, created_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'LOG_SNIPPET',
    'Auth Access Log Extract - IP Anomaly',
    's3://hyrrapp-restricted-audit/evidence/tsi-2026-0001/auth_log_dump_20261113.json',
    'Log dump showing rapid geo-hopping login attempts across 4 continents within 12 minutes.',
    'sha256:e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    'ts-specialist-01',
    'Alex Vance',
    CURRENT_TIMESTAMP - INTERVAL '18 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_audit_events (
    id, investigation_id, investigation_reference, event_type, actor_id, actor_name, action_summary, from_status, to_status, metadata_json, created_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'INVESTIGATION_REGISTERED',
    'system-monitor',
    'Security Telemetry Service',
    'Initial registration of investigation TSI-2026-0001 for credential impersonation.',
    NULL,
    'OPEN',
    '{"category":"IDENTITY_IMPERSONATION","severity":"HIGH","priority":"HIGH"}',
    CURRENT_TIMESTAMP - INTERVAL '1 day'
),
(
    2,
    1,
    'TSI-2026-0001',
    'INVESTIGATOR_ASSIGNED',
    'ts-manager-01',
    'Elena Rostova (T&S Manager)',
    'Assigned investigation to Alex Vance (Trust & Safety Lead).',
    'OPEN',
    'ASSIGNED',
    '{"assignedInvestigatorId":"ts-specialist-01","assignedTeamId":"ts-triage-team"}',
    CURRENT_TIMESTAMP - INTERVAL '1 day'
),
(
    3,
    1,
    'TSI-2026-0001',
    'STATUS_TRANSITIONED',
    'ts-specialist-01',
    'Alex Vance',
    'Investigation transitioned to IN_INVESTIGATION following initial triage.',
    'ASSIGNED',
    'IN_INVESTIGATION',
    '{"rationale":"Triage complete, telemetry verified."}',
    CURRENT_TIMESTAMP - INTERVAL '20 hours'
) ON CONFLICT (id) DO NOTHING;

-- Reset Sequences
SELECT setval(pg_get_serial_sequence('trust_safety_investigations', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_investigations), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_investigation_assignments', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_investigation_assignments), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_investigation_notes', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_investigation_notes), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_related_entities', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_related_entities), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_evidence_references', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_evidence_references), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_audit_events', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_audit_events), 1), true);

