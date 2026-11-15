-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V242.1
-- DOMAIN: TICKET_REOPENING_CANCELLATION_FOLLOWUP_RESOLUTION_CONFIRMATION
-- MODULE: 29 - Ticket Reopening, Cancellation, Follow-Up & Resolution Confirmation
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT TICKET FOLLOW-UPS TABLE
CREATE TABLE IF NOT EXISTS support_ticket_follow_ups (
    id BIGSERIAL PRIMARY KEY,
    follow_up_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    requester_user_id BIGINT NOT NULL,
    requester_email VARCHAR(128) NOT NULL,
    requester_name VARCHAR(128),
    message TEXT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stf_follow_up_id ON support_ticket_follow_ups (follow_up_id);
CREATE INDEX IF NOT EXISTS idx_stf_ticket_id ON support_ticket_follow_ups (ticket_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_stf_public_ref ON support_ticket_follow_ups (public_reference, created_at DESC);

-- 2. SUPPORT TICKET RESOLUTION CONFIRMATIONS TABLE
CREATE TABLE IF NOT EXISTS support_ticket_resolution_confirmations (
    id BIGSERIAL PRIMARY KEY,
    confirmation_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    resolution_id VARCHAR(64),
    outcome VARCHAR(32) NOT NULL, -- 'CONFIRMED_RESOLVED' or 'NOT_RESOLVED'
    feedback_notes TEXT,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(128) NOT NULL,
    actor_name VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_strc_confirmation_id ON support_ticket_resolution_confirmations (confirmation_id);
CREATE INDEX IF NOT EXISTS idx_strc_ticket_id ON support_ticket_resolution_confirmations (ticket_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_strc_public_ref ON support_ticket_resolution_confirmations (public_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_strc_outcome ON support_ticket_resolution_confirmations (outcome);

-- 3. SEED CANONICAL CANCELLED STATUS AND TRANSITIONS IF NOT PRESENT
INSERT INTO support_ticket_status_definitions (code, name, description, is_terminal, display_color, rank_order, is_active)
VALUES
    ('CANCELLED', 'Cancelled', 'Customer or support agent requested cancellation; ticket no longer requires active support', TRUE, '#94A3B8', 7, TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO support_ticket_allowed_transitions (transition_key, from_status, to_status, allowed_roles, requires_reason, requires_resolution_summary, description, is_active)
VALUES
    ('OPEN_TO_CANCELLED', 'OPEN', 'CANCELLED', 'CUSTOMER,SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Customer or agent cancels ticket while awaiting triage', TRUE),
    ('WAITING_FOR_CUSTOMER_TO_CANCELLED', 'WAITING_FOR_CUSTOMER', 'CANCELLED', 'CUSTOMER,SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Customer or agent cancels ticket while in waiting for customer state', TRUE),
    ('WAITING_FOR_SUPPORT_TO_CANCELLED', 'WAITING_FOR_SUPPORT', 'CANCELLED', 'CUSTOMER,SUPPORT_AGENT,ADMIN,SUPER_ADMIN', TRUE, FALSE, 'Customer or agent cancels ticket while on support hold', TRUE)
ON CONFLICT (transition_key) DO NOTHING;

