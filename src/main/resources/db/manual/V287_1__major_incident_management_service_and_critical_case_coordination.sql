-- =====================================================================================
-- HIRRAPP DATABASE MIGRATION V287_1
-- Phase 16: Major Incidents & Enterprise Escalations
-- Module 76: Major Incident Management Service & Critical Case Coordination
-- =====================================================================================

-- Table 1: major_incidents
CREATE TABLE IF NOT EXISTS major_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_reference VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    summary VARCHAR(1000),
    description TEXT NOT NULL,
    category VARCHAR(64) NOT NULL DEFAULT 'SERVICE_OUTAGE',
    severity VARCHAR(32) NOT NULL DEFAULT 'SEV2',
    priority VARCHAR(32) NOT NULL DEFAULT 'P2_HIGH',
    status VARCHAR(64) NOT NULL DEFAULT 'DECLARED',
    severity_justification TEXT NOT NULL,
    declared_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    declared_by_id VARCHAR(64) NOT NULL,
    declared_by_name VARCHAR(255) NOT NULL,
    declared_by_email VARCHAR(255),
    declared_by_role VARCHAR(64),
    incident_commander_id VARCHAR(64),
    incident_commander_name VARCHAR(255),
    incident_commander_email VARCHAR(255),
    incident_commander_assigned_at TIMESTAMP,
    originating_case_id VARCHAR(64),
    originating_case_reference VARCHAR(64),
    affected_service VARCHAR(128),
    resolution_summary TEXT,
    resolution_type VARCHAR(64),
    resolved_by_id VARCHAR(64),
    resolved_by_name VARCHAR(255),
    resolved_at TIMESTAMP,
    closure_notes TEXT,
    closed_by_id VARCHAR(64),
    closed_by_name VARCHAR(255),
    closed_at TIMESTAMP,
    cancellation_reason TEXT,
    cancelled_by_id VARCHAR(64),
    cancelled_by_name VARCHAR(255),
    cancelled_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mi_reference ON major_incidents(incident_reference);
CREATE INDEX IF NOT EXISTS idx_mi_status ON major_incidents(status);
CREATE INDEX IF NOT EXISTS idx_mi_severity ON major_incidents(severity);
CREATE INDEX IF NOT EXISTS idx_mi_priority ON major_incidents(priority);
CREATE INDEX IF NOT EXISTS idx_mi_category ON major_incidents(category);
CREATE INDEX IF NOT EXISTS idx_mi_commander ON major_incidents(incident_commander_id);
CREATE INDEX IF NOT EXISTS idx_mi_declared_at ON major_incidents(declared_at DESC);
CREATE INDEX IF NOT EXISTS idx_mi_updated_at ON major_incidents(updated_at DESC);

-- Table 2: major_incident_case_links
CREATE TABLE IF NOT EXISTS major_incident_case_links (
    id BIGSERIAL PRIMARY KEY,
    link_id VARCHAR(64) NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL,
    case_id VARCHAR(64) NOT NULL,
    case_reference VARCHAR(64) NOT NULL,
    case_title VARCHAR(255),
    case_type VARCHAR(64) DEFAULT 'SUPPORT_TICKET',
    case_status VARCHAR(64),
    case_priority VARCHAR(32),
    association_rationale TEXT,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    associated_by_id VARCHAR(64) NOT NULL,
    associated_by_name VARCHAR(255) NOT NULL,
    associated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_micl_incident FOREIGN KEY (incident_id) REFERENCES major_incidents(id) ON DELETE CASCADE,
    CONSTRAINT uk_micl_incident_case UNIQUE (incident_id, case_id)
);

CREATE INDEX IF NOT EXISTS idx_micl_incident_id ON major_incident_case_links(incident_id);
CREATE INDEX IF NOT EXISTS idx_micl_case_id ON major_incident_case_links(case_id);
CREATE INDEX IF NOT EXISTS idx_micl_case_reference ON major_incident_case_links(case_reference);

-- Table 3: major_incident_assignment_history
CREATE TABLE IF NOT EXISTS major_incident_assignment_history (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL,
    previous_commander_id VARCHAR(64),
    previous_commander_name VARCHAR(255),
    new_commander_id VARCHAR(64) NOT NULL,
    new_commander_name VARCHAR(255) NOT NULL,
    assignment_role VARCHAR(64) NOT NULL DEFAULT 'INCIDENT_COMMANDER',
    assignment_reason TEXT,
    assigned_by_id VARCHAR(64) NOT NULL,
    assigned_by_name VARCHAR(255) NOT NULL,
    assigned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_miah_incident FOREIGN KEY (incident_id) REFERENCES major_incidents(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_miah_incident_id ON major_incident_assignment_history(incident_id);
CREATE INDEX IF NOT EXISTS idx_miah_assigned_at ON major_incident_assignment_history(assigned_at DESC);

-- Table 4: major_incident_timeline_events
CREATE TABLE IF NOT EXISTS major_incident_timeline_events (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL,
    incident_reference VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    event_summary VARCHAR(500) NOT NULL,
    structured_payload TEXT,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mite_incident FOREIGN KEY (incident_id) REFERENCES major_incidents(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_mite_incident_id ON major_incident_timeline_events(incident_id);
CREATE INDEX IF NOT EXISTS idx_mite_occurred_at ON major_incident_timeline_events(occurred_at ASC);
CREATE INDEX IF NOT EXISTS idx_mite_event_type ON major_incident_timeline_events(event_type);

-- Table 5: major_incident_tasks
CREATE TABLE IF NOT EXISTS major_incident_tasks (
    id BIGSERIAL PRIMARY KEY,
    task_reference VARCHAR(64) NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    assigned_to_id VARCHAR(64),
    assigned_to_name VARCHAR(255),
    assigned_team VARCHAR(128),
    due_at TIMESTAMP,
    completion_notes TEXT,
    created_by_id VARCHAR(64) NOT NULL,
    created_by_name VARCHAR(255) NOT NULL,
    completed_by_id VARCHAR(64),
    completed_by_name VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mit_incident FOREIGN KEY (incident_id) REFERENCES major_incidents(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_mit_incident_id ON major_incident_tasks(incident_id);
CREATE INDEX IF NOT EXISTS idx_mit_status ON major_incident_tasks(status);
CREATE INDEX IF NOT EXISTS idx_mit_assigned_to ON major_incident_tasks(assigned_to_id);

-- Table 6: major_incident_notes
CREATE TABLE IF NOT EXISTS major_incident_notes (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL,
    note_category VARCHAR(64) NOT NULL DEFAULT 'OPERATIONAL_UPDATE',
    content TEXT NOT NULL,
    author_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    author_role VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_min_incident FOREIGN KEY (incident_id) REFERENCES major_incidents(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_min_incident_id ON major_incident_notes(incident_id);
CREATE INDEX IF NOT EXISTS idx_min_created_at ON major_incident_notes(created_at DESC);

-- Table 7: major_incident_relationships
CREATE TABLE IF NOT EXISTS major_incident_relationships (
    id BIGSERIAL PRIMARY KEY,
    relationship_id VARCHAR(64) NOT NULL UNIQUE,
    source_incident_id BIGINT NOT NULL,
    target_incident_id BIGINT NOT NULL,
    relationship_type VARCHAR(64) NOT NULL DEFAULT 'RELATES_TO',
    rationale TEXT,
    created_by_id VARCHAR(64) NOT NULL,
    created_by_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mir_source FOREIGN KEY (source_incident_id) REFERENCES major_incidents(id) ON DELETE CASCADE,
    CONSTRAINT fk_mir_target FOREIGN KEY (target_incident_id) REFERENCES major_incidents(id) ON DELETE CASCADE,
    CONSTRAINT ck_mir_no_self_reference CHECK (source_incident_id <> target_incident_id),
    CONSTRAINT uk_mir_source_target_type UNIQUE (source_incident_id, target_incident_id, relationship_type)
);

CREATE INDEX IF NOT EXISTS idx_mir_source_id ON major_incident_relationships(source_incident_id);
CREATE INDEX IF NOT EXISTS idx_mir_target_id ON major_incident_relationships(target_incident_id);

-- =====================================================================================
-- Baseline Seed Data for Module 76
-- =====================================================================================

INSERT INTO major_incidents (
    id, incident_reference, title, summary, description, category, severity, priority, status,
    severity_justification, declared_at, declared_by_id, declared_by_name, declared_by_email, declared_by_role,
    incident_commander_id, incident_commander_name, incident_commander_email, incident_commander_assigned_at,
    affected_service, version, created_at, updated_at
) VALUES (
    1,
    'INC-2026-0001',
    'Primary Gateway Authentication & Webhook Ingestion Outage',
    'Intermittent 502/504 errors on auth and payment webhook callback ingestion endpoints.',
    'Cluster nodes in primary region experiencing connection pool exhaustion following Redis sentinel failover. Impacting candidate logins and recruiter webhook synchronization.',
    'AUTHENTICATION_FAILURE',
    'SEV1',
    'P1_CRITICAL',
    'ACTIVE',
    'SEV1 declared because critical user authentication and payment webhook synchronization are degraded across multiple services.',
    CURRENT_TIMESTAMP - INTERVAL '2 hours',
    '101',
    'Sarah SupportLead',
    'sarah.support@hyrrapp.internal',
    'ROLE_SUPPORT_LEAD',
    '102',
    'Marcus Commander',
    'marcus.commander@hyrrapp.internal',
    CURRENT_TIMESTAMP - INTERVAL '105 minutes',
    'AuthGateway & WebhookIngestion',
    0,
    CURRENT_TIMESTAMP - INTERVAL '2 hours',
    CURRENT_TIMESTAMP - INTERVAL '30 minutes'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO major_incident_case_links (
    id, link_id, incident_id, case_id, case_reference, case_title, case_type, case_status, case_priority,
    association_rationale, is_primary, associated_by_id, associated_by_name, associated_at
) VALUES (
    1,
    'LNK-2026-0001',
    1,
    '1001',
    'TCK-2026-0101',
    'Login loop and timeout on enterprise candidate portal',
    'SUPPORT_TICKET',
    'OPEN',
    'CRITICAL',
    'Customer reporting symptoms matching gateway connection pool saturation.',
    TRUE,
    '101',
    'Sarah SupportLead',
    CURRENT_TIMESTAMP - INTERVAL '110 minutes'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO major_incident_timeline_events (
    id, incident_id, incident_reference, event_type, event_summary, structured_payload, actor_id, actor_name, actor_role, occurred_at
) VALUES (
    1,
    1,
    'INC-2026-0001',
    'INCIDENT_DECLARED',
    'Major Incident INC-2026-0001 declared with SEV1 priority.',
    '{"severity":"SEV1","category":"AUTHENTICATION_FAILURE"}',
    '101',
    'Sarah SupportLead',
    'ROLE_SUPPORT_LEAD',
    CURRENT_TIMESTAMP - INTERVAL '2 hours'
),
(
    2,
    1,
    'INC-2026-0001',
    'COMMANDER_ASSIGNED',
    'Marcus Commander appointed as Incident Commander.',
    '{"commanderId":"102","commanderName":"Marcus Commander"}',
    '101',
    'Sarah SupportLead',
    'ROLE_SUPPORT_LEAD',
    CURRENT_TIMESTAMP - INTERVAL '105 minutes'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO major_incident_tasks (
    id, task_reference, incident_id, title, description, status, priority, assigned_to_id, assigned_to_name,
    assigned_team, due_at, created_by_id, created_by_name, created_at, updated_at
) VALUES (
    1,
    'TSK-2026-0001',
    1,
    'Inspect database connection pool saturation on auth nodes',
    'Check HikariCP metrics on gateway replicas and restart hung connection threads.',
    'IN_PROGRESS',
    'CRITICAL',
    '103',
    'David DevOps',
    'Platform Reliability',
    CURRENT_TIMESTAMP + INTERVAL '1 hour',
    '102',
    'Marcus Commander',
    CURRENT_TIMESTAMP - INTERVAL '90 minutes',
    CURRENT_TIMESTAMP - INTERVAL '30 minutes'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO major_incident_notes (
    id, incident_id, note_category, content, author_id, author_name, author_role, created_at
) VALUES (
    1,
    1,
    'OPERATIONAL_UPDATE',
    'Redis connection counts restored; auth replica restarts in progress to clear leaked pool connections.',
    '102',
    'Marcus Commander',
    'ROLE_ESCALATION_MANAGER',
    CURRENT_TIMESTAMP - INTERVAL '45 minutes'
) ON CONFLICT (id) DO NOTHING;

-- Reset sequence values
SELECT setval('major_incidents_id_seq', (SELECT COALESCE(MAX(id), 0) + 1 FROM major_incidents), false);
SELECT setval('major_incident_case_links_id_seq', (SELECT COALESCE(MAX(id), 0) + 1 FROM major_incident_case_links), false);
SELECT setval('major_incident_assignment_history_id_seq', (SELECT COALESCE(MAX(id), 0) + 1 FROM major_incident_assignment_history), false);
SELECT setval('major_incident_timeline_events_id_seq', (SELECT COALESCE(MAX(id), 0) + 1 FROM major_incident_timeline_events), false);
SELECT setval('major_incident_tasks_id_seq', (SELECT COALESCE(MAX(id), 0) + 1 FROM major_incident_tasks), false);
SELECT setval('major_incident_notes_id_seq', (SELECT COALESCE(MAX(id), 0) + 1 FROM major_incident_notes), false);
SELECT setval('major_incident_relationships_id_seq', (SELECT COALESCE(MAX(id), 0) + 1 FROM major_incident_relationships), false);

