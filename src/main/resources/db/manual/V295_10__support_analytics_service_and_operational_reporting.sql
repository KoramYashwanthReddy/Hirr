-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V295.10
-- DOMAIN: SUPPORT_ANALYTICS_SERVICE_AND_OPERATIONAL_REPORTING
-- MODULE: 96 - Support Analytics Service & Operational Reporting
-- PHASE: 20 - Analytics & Business Intelligence
-- AUTHOR: HirrApp Enterprise Architecture & Analytics Team
-- ==============================================================================

-- 1. ANALYTICS QUERY OPTIMIZATION INDEXES ON SUPPORT_TICKETS
CREATE INDEX IF NOT EXISTS idx_st_analytics_comp_created ON support_tickets (company_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_analytics_comp_status ON support_tickets (company_id, status);
CREATE INDEX IF NOT EXISTS idx_st_analytics_status_created ON support_tickets (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_analytics_resolved_at ON support_tickets (resolved_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_analytics_channel ON support_tickets (channel);
CREATE INDEX IF NOT EXISTS idx_st_analytics_priority ON support_tickets (priority);

-- 2. SUPPORT ANALYTICS AUDIT EVENTS (For auditable reporting and export tracking)
CREATE TABLE IF NOT EXISTS support_analytics_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(128) NOT NULL,
    company_id VARCHAR(64),
    action VARCHAR(64) NOT NULL,
    filter_params TEXT,
    row_count INT NOT NULL DEFAULT 0,
    execution_duration_ms BIGINT NOT NULL DEFAULT 0,
    client_ip VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_saae_event_id ON support_analytics_audit_events (event_id);
CREATE INDEX IF NOT EXISTS idx_saae_user_id ON support_analytics_audit_events (user_id);
CREATE INDEX IF NOT EXISTS idx_saae_company_id ON support_analytics_audit_events (company_id);
CREATE INDEX IF NOT EXISTS idx_saae_action ON support_analytics_audit_events (action);
CREATE INDEX IF NOT EXISTS idx_saae_created_at ON support_analytics_audit_events (created_at DESC);

-- 3. SUPPORT ANALYTICS SAVED FILTERS
CREATE TABLE IF NOT EXISTS support_analytics_saved_filters (
    id BIGSERIAL PRIMARY KEY,
    saved_filter_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    user_id BIGINT NOT NULL,
    company_id VARCHAR(64),
    filter_json TEXT NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sasf_user_id ON support_analytics_saved_filters (user_id);
CREATE INDEX IF NOT EXISTS idx_sasf_company_id ON support_analytics_saved_filters (company_id);

-- 4. SEED CANONICAL DEFAULT REPORT PRESETS
INSERT INTO support_analytics_saved_filters (id, saved_filter_id, name, user_id, company_id, filter_json, is_default, created_at, updated_at)
VALUES
    (1, 'SF-GLOBAL-ALL-TICKETS', 'Default 30-Day Operational View', 1, NULL, '{"preset":"LAST_30_DAYS","status":"","priority":"","category":"","channel":""}', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 'SF-ACTIVE-BACKLOG-VIEW', 'Active Backlog & Critical Tickets', 1, NULL, '{"preset":"ALL_TIME","status":"OPEN,PENDING,IN_PROGRESS","priority":"CRITICAL,HIGH","category":"","channel":""}', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (saved_filter_id) DO NOTHING;

