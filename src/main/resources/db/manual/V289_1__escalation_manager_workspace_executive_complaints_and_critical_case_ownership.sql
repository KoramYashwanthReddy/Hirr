-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V289.1
-- DOMAIN: ESCALATION_MANAGER_WORKSPACE_AND_EXECUTIVE_COMPLAINTS
-- MODULE: 78 - Escalation Manager Workspace, Executive Complaints & Critical Case Ownership
-- PHASE: 16 - Major Incidents & Enterprise Escalations
-- AUTHOR: HirrApp Enterprise Architecture & Security Team
-- ==============================================================================

-- 1. SUPPORT ESCALATIONS TABLE
CREATE TABLE IF NOT EXISTS support_escalations (
    id BIGSERIAL PRIMARY KEY,
    escalation_reference VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    case_reference VARCHAR(64) NOT NULL,
    case_title VARCHAR(255),
    incident_id BIGINT REFERENCES major_incidents(id) ON DELETE SET NULL,
    incident_reference VARCHAR(64),
    company_id BIGINT,
    company_name VARCHAR(255),
    category VARCHAR(64) NOT NULL,
    category_details TEXT,
    reason TEXT NOT NULL,
    priority VARCHAR(32) NOT NULL DEFAULT 'P2_HIGH',
    status VARCHAR(64) NOT NULL DEFAULT 'SUBMITTED',
    requesting_user_id VARCHAR(64) NOT NULL,
    requesting_user_name VARCHAR(255) NOT NULL,
    requesting_user_email VARCHAR(255),
    current_owner_id VARCHAR(64),
    current_owner_name VARCHAR(255),
    current_owner_email VARCHAR(255),
    assigned_manager_id VARCHAR(64),
    assigned_manager_name VARCHAR(255),
    acknowledgement_status VARCHAR(32) NOT NULL DEFAULT 'UNASSIGNED',
    acknowledged_at TIMESTAMP WITHOUT TIME ZONE,
    target_acknowledgement_at TIMESTAMP WITHOUT TIME ZONE,
    target_response_at TIMESTAMP WITHOUT TIME ZONE,
    target_resolution_at TIMESTAMP WITHOUT TIME ZONE,
    is_deadline_breached BOOLEAN NOT NULL DEFAULT false,
    breached_deadline_type VARCHAR(32) DEFAULT 'NONE',
    sla_paused BOOLEAN NOT NULL DEFAULT false,
    sla_pause_reason TEXT,
    rejection_reason TEXT,
    cancellation_reason TEXT,
    resolution_summary TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by_id VARCHAR(64),
    resolved_by_name VARCHAR(255),
    closure_summary TEXT,
    closed_at TIMESTAMP WITHOUT TIME ZONE,
    closed_by_id VARCHAR(64),
    closed_by_name VARCHAR(255),
    reopen_reason TEXT,
    reopened_at TIMESTAMP WITHOUT TIME ZONE,
    reopened_by_id VARCHAR(64),
    reopened_by_name VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sesc_ref ON support_escalations (escalation_reference);
CREATE INDEX IF NOT EXISTS idx_sesc_case_id ON support_escalations (case_id);
CREATE INDEX IF NOT EXISTS idx_sesc_incident_id ON support_escalations (incident_id);
CREATE INDEX IF NOT EXISTS idx_sesc_status ON support_escalations (status);
CREATE INDEX IF NOT EXISTS idx_sesc_priority ON support_escalations (priority);
CREATE INDEX IF NOT EXISTS idx_sesc_owner ON support_escalations (current_owner_id);
CREATE INDEX IF NOT EXISTS idx_sesc_manager ON support_escalations (assigned_manager_id);
CREATE INDEX IF NOT EXISTS idx_sesc_ack_status ON support_escalations (acknowledgement_status);
CREATE INDEX IF NOT EXISTS idx_sesc_created_at ON support_escalations (created_at DESC);

-- 2. EXECUTIVE COMPLAINTS TABLE
CREATE TABLE IF NOT EXISTS executive_complaints (
    id BIGSERIAL PRIMARY KEY,
    complaint_reference VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64),
    case_reference VARCHAR(64),
    escalation_id BIGINT REFERENCES support_escalations(id) ON DELETE SET NULL,
    escalation_reference VARCHAR(64),
    company_id BIGINT,
    company_name VARCHAR(255),
    customer_contact_name VARCHAR(255),
    customer_contact_email VARCHAR(255),
    customer_contact_title VARCHAR(128),
    category VARCHAR(64) NOT NULL DEFAULT 'SERVICE_QUALITY',
    category_details TEXT,
    intake_source VARCHAR(64) NOT NULL DEFAULT 'EXECUTIVE_OUTREACH',
    date_received TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    subject VARCHAR(255) NOT NULL,
    summary TEXT NOT NULL,
    detailed_description TEXT NOT NULL,
    requested_outcome TEXT,
    confidentiality_level VARCHAR(32) NOT NULL DEFAULT 'RESTRICTED',
    status VARCHAR(64) NOT NULL DEFAULT 'RECEIVED',
    assigned_manager_id VARCHAR(64),
    assigned_manager_name VARCHAR(255),
    assigned_manager_email VARCHAR(255),
    outcome_type VARCHAR(64),
    outcome_summary TEXT,
    resolution_summary TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by_id VARCHAR(64),
    resolved_by_name VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_excomp_ref ON executive_complaints (complaint_reference);
CREATE INDEX IF NOT EXISTS idx_excomp_case_id ON executive_complaints (case_id);
CREATE INDEX IF NOT EXISTS idx_excomp_escalation_id ON executive_complaints (escalation_id);
CREATE INDEX IF NOT EXISTS idx_excomp_status ON executive_complaints (status);
CREATE INDEX IF NOT EXISTS idx_excomp_confidentiality ON executive_complaints (confidentiality_level);
CREATE INDEX IF NOT EXISTS idx_excomp_created_at ON executive_complaints (created_at DESC);

-- 3. ESCALATION OWNERSHIP HISTORY TABLE
CREATE TABLE IF NOT EXISTS escalation_ownership_history (
    id BIGSERIAL PRIMARY KEY,
    escalation_id BIGINT NOT NULL REFERENCES support_escalations(id) ON DELETE CASCADE,
    previous_owner_id VARCHAR(64),
    previous_owner_name VARCHAR(255),
    new_owner_id VARCHAR(64) NOT NULL,
    new_owner_name VARCHAR(255) NOT NULL,
    new_owner_email VARCHAR(255),
    handoff_type VARCHAR(32) NOT NULL DEFAULT 'REASSIGNMENT',
    handoff_reason TEXT NOT NULL,
    handoff_summary TEXT,
    pending_tasks TEXT,
    requester_id VARCHAR(64) NOT NULL,
    requester_name VARCHAR(255) NOT NULL,
    assigned_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMP WITHOUT TIME ZONE,
    is_acknowledged BOOLEAN NOT NULL DEFAULT false
);

CREATE INDEX IF NOT EXISTS idx_eoh_escalation_id ON escalation_ownership_history (escalation_id);
CREATE INDEX IF NOT EXISTS idx_eoh_new_owner ON escalation_ownership_history (new_owner_id);
CREATE INDEX IF NOT EXISTS idx_eoh_assigned_at ON escalation_ownership_history (assigned_at DESC);

-- 4. ESCALATION MANAGERIAL DECISIONS TABLE
CREATE TABLE IF NOT EXISTS escalation_managerial_decisions (
    id BIGSERIAL PRIMARY KEY,
    decision_reference VARCHAR(64) NOT NULL UNIQUE,
    escalation_id BIGINT REFERENCES support_escalations(id) ON DELETE CASCADE,
    complaint_id BIGINT REFERENCES executive_complaints(id) ON DELETE CASCADE,
    decision_type VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    rationale TEXT NOT NULL,
    follow_up_requirements TEXT,
    evidence_references TEXT,
    decision_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    superseded_by_id BIGINT,
    decision_maker_id VARCHAR(64) NOT NULL,
    decision_maker_name VARCHAR(255) NOT NULL,
    decision_maker_role VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_emd_ref ON escalation_managerial_decisions (decision_reference);
CREATE INDEX IF NOT EXISTS idx_emd_escalation_id ON escalation_managerial_decisions (escalation_id);
CREATE INDEX IF NOT EXISTS idx_emd_complaint_id ON escalation_managerial_decisions (complaint_id);
CREATE INDEX IF NOT EXISTS idx_emd_type ON escalation_managerial_decisions (decision_type);
CREATE INDEX IF NOT EXISTS idx_emd_status ON escalation_managerial_decisions (decision_status);

-- 5. ESCALATION INTERNAL NOTES TABLE
CREATE TABLE IF NOT EXISTS escalation_internal_notes (
    id BIGSERIAL PRIMARY KEY,
    escalation_id BIGINT REFERENCES support_escalations(id) ON DELETE CASCADE,
    complaint_id BIGINT REFERENCES executive_complaints(id) ON DELETE CASCADE,
    note_type VARCHAR(64) NOT NULL DEFAULT 'INTERNAL_REVIEW',
    is_confidential BOOLEAN NOT NULL DEFAULT false,
    content TEXT NOT NULL,
    author_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    author_role VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ein_escalation_id ON escalation_internal_notes (escalation_id);
CREATE INDEX IF NOT EXISTS idx_ein_complaint_id ON escalation_internal_notes (complaint_id);
CREATE INDEX IF NOT EXISTS idx_ein_created_at ON escalation_internal_notes (created_at DESC);

-- 6. ESCALATION TIMELINE EVENTS TABLE
CREATE TABLE IF NOT EXISTS escalation_timeline_events (
    id BIGSERIAL PRIMARY KEY,
    escalation_id BIGINT REFERENCES support_escalations(id) ON DELETE CASCADE,
    event_type VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    summary TEXT NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ete_escalation_id ON escalation_timeline_events (escalation_id);
CREATE INDEX IF NOT EXISTS idx_ete_created_at ON escalation_timeline_events (created_at DESC);

-- 7. ESCALATION DEADLINES TABLE
CREATE TABLE IF NOT EXISTS escalation_deadlines (
    id BIGSERIAL PRIMARY KEY,
    escalation_id BIGINT NOT NULL REFERENCES support_escalations(id) ON DELETE CASCADE,
    deadline_type VARCHAR(32) NOT NULL,
    target_deadline_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    actual_completed_at TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    breach_minutes BIGINT DEFAULT 0,
    status_change_reason TEXT,
    last_evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_edl_escalation_id ON escalation_deadlines (escalation_id);
CREATE INDEX IF NOT EXISTS idx_edl_status ON escalation_deadlines (status);
CREATE INDEX IF NOT EXISTS idx_edl_target ON escalation_deadlines (target_deadline_at);

-- ==============================================================================
-- BASELINE SEED DATA
-- ==============================================================================

-- Seed Escalation 1 for INC-2026-0001
INSERT INTO support_escalations (
    escalation_reference, case_id, case_reference, case_title,
    incident_id, incident_reference, company_id, company_name,
    category, reason, priority, status,
    requesting_user_id, requesting_user_name, requesting_user_email,
    current_owner_id, current_owner_name, current_owner_email,
    assigned_manager_id, assigned_manager_name,
    acknowledgement_status, acknowledged_at,
    target_acknowledgement_at, target_response_at, target_resolution_at,
    is_deadline_breached, breached_deadline_type, sla_paused,
    version, created_at, updated_at
)
SELECT 
    'ESC-2026-0001', 'CASE-2026-001', 'TKT-2026-001', 'Enterprise Checkout 504 Timeout Escalation',
    mi.id, mi.incident_reference, 1, 'Acme Enterprise Technologies',
    'SERVICE_FAILURE', 'Critical payment outage affecting corporate quarterly renewal renewals.',
    'P1_CRITICAL', 'IN_PROGRESS',
    '1', 'System Administrator', 'admin@hyrrapp.com',
    'specialist.tech@hyrrapp.com', 'Alex Chen (Tech Specialist)', 'specialist.tech@hyrrapp.com',
    'manager.support@hyrrapp.com', 'Emma Davis (Escalation Lead)',
    'ACKNOWLEDGED', CURRENT_TIMESTAMP - INTERVAL '40 minutes',
    CURRENT_TIMESTAMP + INTERVAL '20 minutes', CURRENT_TIMESTAMP + INTERVAL '2 hours', CURRENT_TIMESTAMP + INTERVAL '8 hours',
    false, 'NONE', false,
    0, CURRENT_TIMESTAMP - INTERVAL '1 hour', CURRENT_TIMESTAMP - INTERVAL '40 minutes'
FROM major_incidents mi
WHERE mi.incident_reference = 'INC-2026-0001'
ON CONFLICT (escalation_reference) DO NOTHING;

-- Seed Ownership History for Escalation 1
INSERT INTO escalation_ownership_history (
    escalation_id, previous_owner_id, previous_owner_name,
    new_owner_id, new_owner_name, new_owner_email,
    handoff_type, handoff_reason, handoff_summary, pending_tasks,
    requester_id, requester_name, assigned_at, acknowledged_at, is_acknowledged
)
SELECT 
    se.id, NULL, NULL,
    'specialist.tech@hyrrapp.com', 'Alex Chen (Tech Specialist)', 'specialist.tech@hyrrapp.com',
    'INITIAL_ASSIGNMENT', 'Designated lead specialist for checkout gateway triage',
    'Initial assignment upon P1 critical escalation declaration',
    'Inspect edge cluster connection pools and review gateway trace logs',
    'manager.support@hyrrapp.com', 'Emma Davis (Escalation Lead)',
    CURRENT_TIMESTAMP - INTERVAL '1 hour', CURRENT_TIMESTAMP - INTERVAL '40 minutes', true
FROM support_escalations se
WHERE se.escalation_reference = 'ESC-2026-0001'
ON CONFLICT DO NOTHING;

-- Seed Deadlines for Escalation 1
INSERT INTO escalation_deadlines (
    escalation_id, deadline_type, target_deadline_at, actual_completed_at, status, breach_minutes
)
SELECT 
    se.id, 'ACKNOWLEDGEMENT', CURRENT_TIMESTAMP - INTERVAL '30 minutes', CURRENT_TIMESTAMP - INTERVAL '40 minutes', 'MET', 0
FROM support_escalations se
WHERE se.escalation_reference = 'ESC-2026-0001'
ON CONFLICT DO NOTHING;

INSERT INTO escalation_deadlines (
    escalation_id, deadline_type, target_deadline_at, actual_completed_at, status, breach_minutes
)
SELECT 
    se.id, 'FIRST_RESPONSE', CURRENT_TIMESTAMP + INTERVAL '2 hours', NULL, 'PENDING', 0
FROM support_escalations se
WHERE se.escalation_reference = 'ESC-2026-0001'
ON CONFLICT DO NOTHING;

-- Seed Executive Complaint
INSERT INTO executive_complaints (
    complaint_reference, case_id, case_reference, escalation_id, escalation_reference,
    company_id, company_name, customer_contact_name, customer_contact_email, customer_contact_title,
    category, intake_source, date_received, subject, summary, detailed_description,
    requested_outcome, confidentiality_level, status,
    assigned_manager_id, assigned_manager_name, assigned_manager_email,
    version, created_at, updated_at
)
SELECT 
    'CMP-2026-0001', 'CASE-2026-001', 'TKT-2026-001', se.id, se.escalation_reference,
    1, 'Acme Enterprise Technologies', 'Rachel Sterling', 'rachel.sterling@acme.com', 'VP of Talent Operations',
    'BUSINESS_DISRUPTION', 'EXECUTIVE_OUTREACH', CURRENT_TIMESTAMP - INTERVAL '50 minutes',
    'Board Escalation: Executive recruitment portal unavailable during Q4 hiring drive',
    'High-visibility executive complaint regarding recruitment platform payment failure during critical campus recruitment drive.',
    'Acme VP reached out directly to HirrApp executive team stating 45 recruiter accounts experienced 504 gateway timeouts when attempting to post corporate job openings.',
    'Immediate restoration of job posting capabilities and credit waiver for affected quarterly invoices.',
    'RESTRICTED', 'UNDER_REVIEW',
    'manager.support@hyrrapp.com', 'Emma Davis (Escalation Lead)', 'manager.support@hyrrapp.com',
    0, CURRENT_TIMESTAMP - INTERVAL '50 minutes', CURRENT_TIMESTAMP - INTERVAL '30 minutes'
FROM support_escalations se
WHERE se.escalation_reference = 'ESC-2026-0001'
ON CONFLICT (complaint_reference) DO NOTHING;

-- Seed Managerial Decision
INSERT INTO escalation_managerial_decisions (
    decision_reference, escalation_id, complaint_id, decision_type,
    title, rationale, follow_up_requirements, evidence_references,
    decision_status, decision_maker_id, decision_maker_name, decision_maker_role
)
SELECT 
    'DEC-2026-0001', se.id, ec.id, 'ESCALATION_ACCEPTED',
    'Escalation Accepted as Critical P1 with Dedicated Engineering Swarm',
    'Verified payment gateway telemetry confirms high failure rate impacting Acme Enterprise and 4 other tier-1 corporate clients. Direct executive visibility requires designated commander oversight.',
    'Provide hourly status updates to Acme VP and coordinate with Technical Operations team.',
    'LOG-EDGE-GW-504, METRIC-CONN-POOL-EXHAUSTION',
    'ACTIVE', 'manager.support@hyrrapp.com', 'Emma Davis (Escalation Lead)', 'ROLE_ESCALATION_MANAGER'
FROM support_escalations se
JOIN executive_complaints ec ON ec.escalation_id = se.id
WHERE se.escalation_reference = 'ESC-2026-0001'
ON CONFLICT (decision_reference) DO NOTHING;

-- Seed Timeline Event
INSERT INTO escalation_timeline_events (
    escalation_id, event_type, previous_state, new_state, summary, actor_id, actor_name, actor_role
)
SELECT 
    se.id, 'ESCALATION_CREATED', NULL, 'SUBMITTED',
    'Escalation created for Case TKT-2026-001 by System Administrator',
    '1', 'System Administrator', 'ROLE_SUPPORT_MANAGER'
FROM support_escalations se
WHERE se.escalation_reference = 'ESC-2026-0001'
ON CONFLICT DO NOTHING;

INSERT INTO escalation_timeline_events (
    escalation_id, event_type, previous_state, new_state, summary, actor_id, actor_name, actor_role
)
SELECT 
    se.id, 'OWNERSHIP_ASSIGNED', 'UNASSIGNED', 'ASSIGNED',
    'Ownership assigned to Alex Chen (Tech Specialist)',
    'manager.support@hyrrapp.com', 'Emma Davis (Escalation Lead)', 'ROLE_ESCALATION_MANAGER'
FROM support_escalations se
WHERE se.escalation_reference = 'ESC-2026-0001'
ON CONFLICT DO NOTHING;

