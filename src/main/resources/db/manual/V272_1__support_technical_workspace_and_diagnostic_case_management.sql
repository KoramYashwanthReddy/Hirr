-- ============================================================================
-- V272_1__support_technical_workspace_and_diagnostic_case_management.sql
-- Module 61: Technical Support Workspace & Diagnostic Case Management
-- Phase 13: Technical Support & Problem Management
-- ============================================================================

-- 1. Table: support_diagnostic_cases
CREATE TABLE IF NOT EXISTS support_diagnostic_cases (
    id BIGSERIAL PRIMARY KEY,
    case_id VARCHAR(64) NOT NULL UNIQUE,
    case_reference VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(64),
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    company_id VARCHAR(64),
    category VARCHAR(64) NOT NULL DEFAULT 'SYSTEM_ERROR',
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    priority VARCHAR(32) NOT NULL DEFAULT 'P3',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    assigned_engineer_id VARCHAR(128),
    assigned_engineer_name VARCHAR(128),
    owning_team_id VARCHAR(64),
    owning_team_name VARCHAR(128),
    environment VARCHAR(64) NOT NULL DEFAULT 'PRODUCTION',
    affected_feature VARCHAR(128),
    reproduction_status VARCHAR(64) NOT NULL DEFAULT 'NOT_ATTEMPTED',
    due_at TIMESTAMP,
    resolution_summary TEXT,
    resolution_cause_type VARCHAR(64),
    resolution_notes TEXT,
    resolved_by VARCHAR(128),
    resolved_at TIMESTAMP,
    reopened_by VARCHAR(128),
    reopened_at TIMESTAMP,
    reopen_reason TEXT,
    reopen_count INT NOT NULL DEFAULT 0,
    created_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sdc_case_id ON support_diagnostic_cases(case_id);
CREATE INDEX IF NOT EXISTS idx_sdc_case_ref ON support_diagnostic_cases(case_reference);
CREATE INDEX IF NOT EXISTS idx_sdc_ticket_ref ON support_diagnostic_cases(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sdc_status ON support_diagnostic_cases(status);
CREATE INDEX IF NOT EXISTS idx_sdc_assigned_eng ON support_diagnostic_cases(assigned_engineer_id);
CREATE INDEX IF NOT EXISTS idx_sdc_owning_team ON support_diagnostic_cases(owning_team_id);
CREATE INDEX IF NOT EXISTS idx_sdc_severity ON support_diagnostic_cases(severity);
CREATE INDEX IF NOT EXISTS idx_sdc_priority ON support_diagnostic_cases(priority);
CREATE INDEX IF NOT EXISTS idx_sdc_created_at ON support_diagnostic_cases(created_at DESC);

-- 2. Table: support_diagnostic_investigation_entries
CREATE TABLE IF NOT EXISTS support_diagnostic_investigation_entries (
    id BIGSERIAL PRIMARY KEY,
    entry_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    entry_type VARCHAR(64) NOT NULL,
    summary VARCHAR(255) NOT NULL,
    details TEXT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'INTERNAL_ONLY',
    author_id VARCHAR(128) NOT NULL,
    author_name VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sdie_case_id ON support_diagnostic_investigation_entries(case_id);
CREATE INDEX IF NOT EXISTS idx_sdie_entry_type ON support_diagnostic_investigation_entries(entry_type);
CREATE INDEX IF NOT EXISTS idx_sdie_visibility ON support_diagnostic_investigation_entries(visibility);
CREATE INDEX IF NOT EXISTS idx_sdie_created_at ON support_diagnostic_investigation_entries(created_at ASC);

-- 3. Table: support_diagnostic_evidence_references
CREATE TABLE IF NOT EXISTS support_diagnostic_evidence_references (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    evidence_type VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    content_payload TEXT,
    attachment_id VARCHAR(64),
    visibility VARCHAR(32) NOT NULL DEFAULT 'INTERNAL_ONLY',
    is_sensitive BOOLEAN NOT NULL DEFAULT FALSE,
    author_id VARCHAR(128) NOT NULL,
    author_name VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sder_case_id ON support_diagnostic_evidence_references(case_id);
CREATE INDEX IF NOT EXISTS idx_sder_evidence_type ON support_diagnostic_evidence_references(evidence_type);
CREATE INDEX IF NOT EXISTS idx_sder_created_at ON support_diagnostic_evidence_references(created_at DESC);

-- 4. Table: support_diagnostic_case_relationships
CREATE TABLE IF NOT EXISTS support_diagnostic_case_relationships (
    id BIGSERIAL PRIMARY KEY,
    relationship_id VARCHAR(64) NOT NULL UNIQUE,
    source_case_id VARCHAR(64) NOT NULL,
    target_case_id VARCHAR(64) NOT NULL,
    relationship_type VARCHAR(64) NOT NULL,
    notes TEXT,
    created_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sdcr_source_target_type UNIQUE (source_case_id, target_case_id, relationship_type)
);

CREATE INDEX IF NOT EXISTS idx_sdcr_source_case ON support_diagnostic_case_relationships(source_case_id);
CREATE INDEX IF NOT EXISTS idx_sdcr_target_case ON support_diagnostic_case_relationships(target_case_id);
CREATE INDEX IF NOT EXISTS idx_sdcr_rel_type ON support_diagnostic_case_relationships(relationship_type);

-- 5. Table: support_diagnostic_handoff_records
CREATE TABLE IF NOT EXISTS support_diagnostic_handoff_records (
    id BIGSERIAL PRIMARY KEY,
    handoff_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    from_engineer_id VARCHAR(128),
    from_engineer_name VARCHAR(128),
    from_team_id VARCHAR(64),
    from_team_name VARCHAR(128),
    to_engineer_id VARCHAR(128),
    to_engineer_name VARCHAR(128),
    to_team_id VARCHAR(64),
    to_team_name VARCHAR(128),
    reason TEXT NOT NULL,
    investigation_summary TEXT,
    outstanding_questions TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    initiated_by VARCHAR(128) NOT NULL,
    response_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sdhr_case_id ON support_diagnostic_handoff_records(case_id);
CREATE INDEX IF NOT EXISTS idx_sdhr_to_eng ON support_diagnostic_handoff_records(to_engineer_id);
CREATE INDEX IF NOT EXISTS idx_sdhr_to_team ON support_diagnostic_handoff_records(to_team_id);
CREATE INDEX IF NOT EXISTS idx_sdhr_status ON support_diagnostic_handoff_records(status);

-- 6. Table: support_diagnostic_case_activities
CREATE TABLE IF NOT EXISTS support_diagnostic_case_activities (
    id BIGSERIAL PRIMARY KEY,
    activity_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    activity_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(128) NOT NULL,
    actor_name VARCHAR(128) NOT NULL,
    actor_role VARCHAR(64),
    previous_value VARCHAR(255),
    new_value VARCHAR(255),
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sdca_case_id ON support_diagnostic_case_activities(case_id);
CREATE INDEX IF NOT EXISTS idx_sdca_created_at ON support_diagnostic_case_activities(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sdca_actor ON support_diagnostic_case_activities(actor_id);

-- Seed Data: Sample diagnostic cases linked to support tickets
INSERT INTO support_diagnostic_cases (
    case_id, case_reference, ticket_reference, title, description, company_id,
    category, severity, priority, status, assigned_engineer_id, assigned_engineer_name,
    owning_team_id, owning_team_name, environment, affected_feature, reproduction_status,
    created_by, created_at, updated_at
) VALUES 
(
    'CASE-TECH-1001', 'TC-2026-00001', 'TICK-2026-00001', 'Intermittent SSL Handshake Timeout on Webhook Ingestion',
    'Third-party webhook ingestion drops connections during traffic spikes between 09:00 and 11:00 UTC.',
    'COMP-ALPHA-01', 'INTEGRATION_FAILURE', 'HIGH', 'P2', 'IN_PROGRESS',
    'eng-john-doe', 'John Doe (Lead Tech Support)', 'TEAM-TECH-ENG', 'Technical Escalation Team',
    'PRODUCTION', 'Webhook Receiver', 'REPRODUCED',
    'tech-admin', CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 hour'
),
(
    'CASE-TECH-1002', 'TC-2026-00002', 'TICK-2026-00002', 'Database Deadlock During Concurrent Batch Invoice Generation',
    'Postgres reports serialization failure / deadlock error 40P01 when recurring billing job runs alongside manual invoice finalization.',
    'COMP-BETA-02', 'DATA_INTEGRITY', 'CRITICAL', 'P1', 'TRIAGED',
    NULL, NULL, 'TEAM-TECH-ENG', 'Technical Escalation Team',
    'PRODUCTION', 'Billing Engine', 'REPRODUCED',
    'tech-admin', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '3 hours'
),
(
    'CASE-TECH-1003', 'TC-2026-00003', NULL, 'Memory Leak Warning in WebSocket Session Registry Under High Connection Churn',
    'Heap memory usage steadily increases over 48 hours when clients frequently reconnect under unstable network conditions.',
    NULL, 'PERFORMANCE_DEGRADATION', 'MEDIUM', 'P3', 'OPEN',
    NULL, NULL, 'TEAM-TECH-ENG', 'Technical Escalation Team',
    'PRODUCTION', 'Notification Gateway', 'NOT_ATTEMPTED',
    'eng-alice-smith', CURRENT_TIMESTAMP - INTERVAL '12 hours', CURRENT_TIMESTAMP - INTERVAL '12 hours'
)
ON CONFLICT (case_id) DO NOTHING;

-- Seed Data: Initial investigation entry
INSERT INTO support_diagnostic_investigation_entries (
    entry_id, case_id, entry_type, summary, details, visibility, author_id, author_name, created_at, updated_at
) VALUES 
(
    'ENTRY-TECH-1001', 'CASE-TECH-1001', 'REPRODUCTION_ATTEMPT',
    'Successfully reproduced with JMeter at 50 concurrent TLS connections',
    'Simulated 50 simultaneous TLS handshakes with RSA 2048 certs. Observed 4% connection timeout rate due to TLS session cache saturation.',
    'INTERNAL_ONLY', 'eng-john-doe', 'John Doe (Lead Tech Support)', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '1 day'
)
ON CONFLICT (entry_id) DO NOTHING;

-- Seed Data: Initial evidence reference
INSERT INTO support_diagnostic_evidence_references (
    evidence_id, case_id, evidence_type, title, description, content_payload, visibility, is_sensitive, author_id, author_name, created_at
) VALUES 
(
    'EVID-TECH-1001', 'CASE-TECH-1001', 'LOG_SNIPPET',
    'NGINX upstream handshake timeout log snippet',
    'Captured from edge gateway server node-03 at 10:14:22 UTC',
    '2026/11/12 10:14:22 [error] 14210#0: *8491 SSL_do_handshake() failed (SSL: error:14094438:SSL routines:ssl3_read_bytes:tlsv1 alert internal error) while SSL handshaking to upstream',
    'INTERNAL_ONLY', false, 'eng-john-doe', 'John Doe (Lead Tech Support)', CURRENT_TIMESTAMP - INTERVAL '1 day'
)
ON CONFLICT (evidence_id) DO NOTHING;

-- Seed Data: Initial activity
INSERT INTO support_diagnostic_case_activities (
    activity_id, case_id, activity_type, actor_id, actor_name, actor_role, previous_value, new_value, details, created_at
) VALUES 
(
    'ACT-TECH-1001', 'CASE-TECH-1001', 'CREATED', 'tech-admin', 'System Admin', 'SUPPORT_ADMIN',
    NULL, 'OPEN', 'Case opened from ticket TICK-2026-00001', CURRENT_TIMESTAMP - INTERVAL '2 days'
),
(
    'ACT-TECH-1002', 'CASE-TECH-1001', 'ASSIGNED', 'tech-admin', 'System Admin', 'SUPPORT_ADMIN',
    NULL, 'eng-john-doe', 'Assigned to John Doe (Lead Tech Support)', CURRENT_TIMESTAMP - INTERVAL '2 days'
)
ON CONFLICT (activity_id) DO NOTHING;

