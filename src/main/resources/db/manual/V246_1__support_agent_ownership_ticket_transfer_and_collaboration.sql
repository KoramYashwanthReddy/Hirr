-- =============================================================================
-- V246_1: SUPPORT AGENT OWNERSHIP, TICKET TRANSFER & COLLABORATIVE CASE HANDLING
-- MODULE 33: Phase 7 (Agent Workspace & Queue Management, Module 3 of 5)
-- =============================================================================

-- 1. EXTEND SUPPORT TICKETS TABLE WITH INDIVIDUAL ASSIGNEE ATTRIBUTES
ALTER TABLE support_tickets 
    ADD COLUMN IF NOT EXISTS assigned_agent_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS assigned_agent_name VARCHAR(128),
    ADD COLUMN IF NOT EXISTS assigned_agent_email VARCHAR(128),
    ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_st_assigned_agent ON support_tickets (assigned_agent_id);
CREATE INDEX IF NOT EXISTS idx_st_agent_status ON support_tickets (assigned_agent_id, status);

-- 2. CREATE SUPPORT TICKET OWNERSHIP HISTORY TABLE (IMMUTABLE AUDIT TRAIL)
CREATE TABLE IF NOT EXISTS support_ticket_ownership_history (
    id BIGSERIAL PRIMARY KEY,
    history_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    ticket_reference VARCHAR(32) NOT NULL,
    previous_agent_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    previous_agent_email VARCHAR(128),
    previous_agent_name VARCHAR(128),
    new_agent_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    new_agent_email VARCHAR(128),
    new_agent_name VARCHAR(128),
    previous_queue_id VARCHAR(64) REFERENCES support_queues(queue_id) ON DELETE SET NULL,
    new_queue_id VARCHAR(64) REFERENCES support_queues(queue_id) ON DELETE SET NULL,
    operation_type VARCHAR(32) NOT NULL, -- ASSIGN, REASSIGN, UNASSIGN, TRANSFER_SAME_QUEUE, TRANSFER_CROSS_QUEUE
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_email VARCHAR(128) NOT NULL,
    reason TEXT,
    handoff_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_stoh_ticket_ref ON support_ticket_ownership_history (ticket_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_stoh_new_agent ON support_ticket_ownership_history (new_agent_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_stoh_actor ON support_ticket_ownership_history (actor_user_id);
CREATE INDEX IF NOT EXISTS idx_stoh_operation ON support_ticket_ownership_history (operation_type);

