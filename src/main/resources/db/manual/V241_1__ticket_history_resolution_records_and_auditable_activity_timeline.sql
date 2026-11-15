-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V241.1
-- DOMAIN: TICKET_HISTORY_RESOLUTION_RECORDS_AND_AUDITABLE_ACTIVITY_TIMELINE
-- MODULE: 25 - Ticket History, Resolution Records & Auditable Activity Timeline
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT TICKET ACTIVITY HISTORY TABLE (Append-Only Event Ledger)
CREATE TABLE IF NOT EXISTS support_ticket_history (
    id BIGSERIAL PRIMARY KEY,
    history_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    activity_type VARCHAR(64) NOT NULL,
    summary VARCHAR(255) NOT NULL,
    description TEXT,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(128) NOT NULL,
    actor_display_name VARCHAR(128),
    actor_type VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER',
    previous_value TEXT,
    new_value TEXT,
    field_name VARCHAR(64),
    reason TEXT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER_VISIBLE',
    metadata_json TEXT,
    correlation_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sth_history_id ON support_ticket_history (history_id);
CREATE INDEX IF NOT EXISTS idx_sth_ticket_time ON support_ticket_history (ticket_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sth_ref_time ON support_ticket_history (public_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sth_activity_type ON support_ticket_history (activity_type);
CREATE INDEX IF NOT EXISTS idx_sth_visibility ON support_ticket_history (visibility);

-- 2. SUPPORT TICKET RESOLUTIONS TABLE (Dedicated Resolution Entity)
CREATE TABLE IF NOT EXISTS support_ticket_resolutions (
    id BIGSERIAL PRIMARY KEY,
    resolution_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    resolution_summary TEXT NOT NULL,
    resolution_category VARCHAR(64) NOT NULL DEFAULT 'WORKAROUND_PROVIDED',
    resolution_method VARCHAR(64) NOT NULL DEFAULT 'IN_APP_CONFIGURATION',
    resolved_by_user_id BIGINT NOT NULL,
    resolved_by_email VARCHAR(128) NOT NULL,
    resolved_by_name VARCHAR(128),
    supporting_evidence_url VARCHAR(255),
    resolution_version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_str_resolution_id ON support_ticket_resolutions (resolution_id);
CREATE INDEX IF NOT EXISTS idx_str_ticket_id ON support_ticket_resolutions (ticket_id);
CREATE INDEX IF NOT EXISTS idx_str_public_ref ON support_ticket_resolutions (public_reference);

