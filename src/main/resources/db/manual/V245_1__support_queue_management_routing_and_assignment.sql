-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V245.1
-- DOMAIN: SUPPORT_QUEUE_MANAGEMENT_ROUTING_AND_ASSIGNMENT
-- MODULE: 32 - Support Queue Management, Routing & Assignment Service
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. Support Queues
CREATE TABLE IF NOT EXISTS support_queues (
    id BIGSERIAL PRIMARY KEY,
    queue_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    company_id VARCHAR(64),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    supported_categories TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sq_scope_enabled ON support_queues (scope_type, company_id, enabled);
CREATE INDEX IF NOT EXISTS idx_sq_is_default ON support_queues (is_default, enabled);

-- 2. Support Queue Memberships
CREATE TABLE IF NOT EXISTS support_queue_memberships (
    id BIGSERIAL PRIMARY KEY,
    membership_id VARCHAR(64) NOT NULL UNIQUE,
    queue_id VARCHAR(64) NOT NULL REFERENCES support_queues (queue_id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(120),
    user_name VARCHAR(120),
    role VARCHAR(64) NOT NULL DEFAULT 'MEMBER',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    assigned_by VARCHAR(120),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sqm_queue_user UNIQUE (queue_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_sqm_user ON support_queue_memberships (user_id, active);
CREATE INDEX IF NOT EXISTS idx_sqm_queue_active ON support_queue_memberships (queue_id, active);

-- 3. Ticket Routing Rules
CREATE TABLE IF NOT EXISTS support_routing_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    evaluation_priority INT NOT NULL DEFAULT 100,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    company_id VARCHAR(64),
    destination_queue_id VARCHAR(64) NOT NULL REFERENCES support_queues (queue_id),
    stop_processing BOOLEAN NOT NULL DEFAULT TRUE,
    conditions_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_srr_eval_order ON support_routing_rules (scope_type, company_id, enabled, evaluation_priority ASC, id ASC);

-- 4. Ticket Routing Decision History
CREATE TABLE IF NOT EXISTS support_ticket_routing_history (
    id BIGSERIAL PRIMARY KEY,
    history_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL,
    source_queue_id VARCHAR(64),
    destination_queue_id VARCHAR(64) NOT NULL REFERENCES support_queues (queue_id),
    applied_rule_id VARCHAR(64),
    routing_type VARCHAR(32) NOT NULL DEFAULT 'AUTOMATIC',
    reason VARCHAR(500),
    routed_by_user_id BIGINT,
    routed_by_email VARCHAR(120),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_strh_ticket_ref ON support_ticket_routing_history (ticket_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_strh_queue ON support_ticket_routing_history (destination_queue_id, created_at DESC);

-- 5. Add Queue Reference to Support Tickets table if exists
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_queue_id VARCHAR(64);
CREATE INDEX IF NOT EXISTS idx_st_queue_updated ON support_tickets (assigned_queue_id, updated_at DESC);

