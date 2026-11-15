-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V240.1
-- DOMAIN: TICKET_LIFECYCLE_STATE_MACHINE_AND_STATUS_TRANSITIONS
-- MODULE: 24 - Ticket Lifecycle State Machine & Validated Status Transitions
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT TICKET STATUS DEFINITIONS TABLE
CREATE TABLE IF NOT EXISTS support_ticket_status_definitions (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    is_terminal BOOLEAN NOT NULL DEFAULT FALSE,
    display_color VARCHAR(16) NOT NULL DEFAULT '#3B82F6',
    rank_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_st_status_def_code ON support_ticket_status_definitions (code);
CREATE INDEX IF NOT EXISTS idx_st_status_def_rank ON support_ticket_status_definitions (rank_order ASC);
CREATE INDEX IF NOT EXISTS idx_st_status_def_active ON support_ticket_status_definitions (is_active);

-- 2. SUPPORT TICKET ALLOWED TRANSITIONS TABLE
CREATE TABLE IF NOT EXISTS support_ticket_allowed_transitions (
    id BIGSERIAL PRIMARY KEY,
    transition_key VARCHAR(64) NOT NULL UNIQUE,
    from_status VARCHAR(32) NOT NULL,
    to_status VARCHAR(32) NOT NULL,
    allowed_roles VARCHAR(128) NOT NULL DEFAULT 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN',
    requires_reason BOOLEAN NOT NULL DEFAULT FALSE,
    requires_resolution_summary BOOLEAN NOT NULL DEFAULT FALSE,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_st_trans_key ON support_ticket_allowed_transitions (transition_key);
CREATE UNIQUE INDEX IF NOT EXISTS idx_st_trans_from_to ON support_ticket_allowed_transitions (from_status, to_status);
CREATE INDEX IF NOT EXISTS idx_st_trans_from ON support_ticket_allowed_transitions (from_status);
CREATE INDEX IF NOT EXISTS idx_st_trans_active ON support_ticket_allowed_transitions (is_active);

-- 3. EXTEND SUPPORT TICKETS TABLE FOR LIFECYCLE TRACKING
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS resolution_summary TEXT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS waiting_reason TEXT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS resolved_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_st_resolved_at ON support_tickets (resolved_at);
CREATE INDEX IF NOT EXISTS idx_st_closed_at ON support_tickets (closed_at);

-- 4. SEED CANONICAL STATUS DEFINITIONS
INSERT INTO support_ticket_status_definitions (code, name, description, is_terminal, display_color, rank_order, is_active)
VALUES
    ('OPEN', 'Open', 'Ticket received and awaiting initial triage, investigation, or assignment', FALSE, '#3B82F6', 1, TRUE),
    ('IN_PROGRESS', 'In Progress', 'Actively being investigated, reproduced, or worked on by the support team', FALSE, '#F59E0B', 2, TRUE),
    ('WAITING_FOR_CUSTOMER', 'Waiting for Customer', 'Blocked awaiting additional context, logs, verification, or response from customer', FALSE, '#8B5CF6', 3, TRUE),
    ('WAITING_FOR_SUPPORT', 'Waiting for Support', 'Blocked awaiting internal engineering fix, infrastructure change, or vendor escalation', FALSE, '#EC4899', 4, TRUE),
    ('RESOLVED', 'Resolved', 'Remediation provided, workaround deployed, or inquiry satisfactorily answered', FALSE, '#10B981', 5, TRUE),
    ('CLOSED', 'Closed', 'Archived terminal state; resolution accepted or confirmed with no further work required', TRUE, '#6B7280', 6, TRUE)
ON CONFLICT (code) DO UPDATE SET
    name = EXCLUDED.name,
    description = EXCLUDED.description,
    is_terminal = EXCLUDED.is_terminal,
    display_color = EXCLUDED.display_color,
    rank_order = EXCLUDED.rank_order,
    is_active = EXCLUDED.is_active,
    updated_at = CURRENT_TIMESTAMP;

-- 5. SEED CANONICAL ALLOWED TRANSITIONS (14 Deterministic Transitions)
INSERT INTO support_ticket_allowed_transitions (transition_key, from_status, to_status, allowed_roles, requires_reason, requires_resolution_summary, description, is_active)
VALUES
    ('OPEN_TO_IN_PROGRESS', 'OPEN', 'IN_PROGRESS', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, FALSE, 'Support agent initiates investigation and triage work', TRUE),
    ('OPEN_TO_WAITING_FOR_CUSTOMER', 'OPEN', 'WAITING_FOR_CUSTOMER', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Agent requests reproduction steps or logs from customer during triage', TRUE),
    ('OPEN_TO_WAITING_FOR_SUPPORT', 'OPEN', 'WAITING_FOR_SUPPORT', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Triage identifies internal upstream dependency requiring engineering hold', TRUE),
    ('OPEN_TO_RESOLVED', 'OPEN', 'RESOLVED', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, TRUE, 'Direct resolution from triage with documented resolution summary', TRUE),
    ('IN_PROGRESS_TO_OPEN', 'IN_PROGRESS', 'OPEN', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, FALSE, 'Reassign or return ticket to general triage pool', TRUE),
    ('IN_PROGRESS_TO_WAITING_FOR_CUSTOMER', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Work blocked pending customer reply or environment access', TRUE),
    ('IN_PROGRESS_TO_WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_SUPPORT', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Work blocked pending internal infrastructure or engineering release', TRUE),
    ('IN_PROGRESS_TO_RESOLVED', 'IN_PROGRESS', 'RESOLVED', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, TRUE, 'Investigation concluded and solution delivered to customer', TRUE),
    ('WAITING_FOR_CUSTOMER_TO_IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'IN_PROGRESS', 'CUSTOMER,SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, FALSE, 'Customer response received or agent resumes active work', TRUE),
    ('WAITING_FOR_CUSTOMER_TO_RESOLVED', 'WAITING_FOR_CUSTOMER', 'RESOLVED', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, TRUE, 'Customer verified fix or confirmed solution', TRUE),
    ('WAITING_FOR_SUPPORT_TO_IN_PROGRESS', 'WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, FALSE, 'Internal blocker resolved; agent resumes investigation', TRUE),
    ('WAITING_FOR_SUPPORT_TO_RESOLVED', 'WAITING_FOR_SUPPORT', 'RESOLVED', 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, TRUE, 'Internal remediation completed and fix verified', TRUE),
    ('RESOLVED_TO_CLOSED', 'RESOLVED', 'CLOSED', 'CUSTOMER,SUPPORT_AGENT,ADMIN,SUPER_ADMIN', FALSE, FALSE, 'Customer or support agent confirms resolution and finalizes ticket closure', TRUE),
    ('RESOLVED_TO_IN_PROGRESS', 'RESOLVED', 'IN_PROGRESS', 'CUSTOMER,SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Customer or support agent reopens ticket due to recurring defect or incomplete fix', TRUE)
ON CONFLICT (transition_key) DO UPDATE SET
    from_status = EXCLUDED.from_status,
    to_status = EXCLUDED.to_status,
    allowed_roles = EXCLUDED.allowed_roles,
    requires_reason = EXCLUDED.requires_reason,
    requires_resolution_summary = EXCLUDED.requires_resolution_summary,
    description = EXCLUDED.description,
    is_active = EXCLUDED.is_active,
    updated_at = CURRENT_TIMESTAMP;

