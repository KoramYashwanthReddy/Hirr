-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V295.11
-- DOMAIN: AGENT_TEAM_QUEUE_DEPARTMENT_PERFORMANCE_ANALYTICS
-- MODULE: 97 - Agent, Team, Queue & Department Performance Analytics
-- PHASE: 20 - Analytics & Business Intelligence
-- AUTHOR: HirrApp Enterprise Architecture & Analytics Team
-- ==============================================================================

-- 1. PERFORMANCE ANALYTICS QUERY OPTIMIZATION INDEXES
CREATE INDEX IF NOT EXISTS idx_st_perf_agent_status ON support_tickets (assigned_agent_id, status);
CREATE INDEX IF NOT EXISTS idx_st_perf_agent_resolved ON support_tickets (assigned_agent_id, resolved_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_perf_team_status ON support_tickets (assigned_team_id, status);
CREATE INDEX IF NOT EXISTS idx_st_perf_queue_status ON support_tickets (assigned_queue_id, status);

-- 2. PERFORMANCE ANALYTICS AUDIT EVENTS TABLE
CREATE TABLE IF NOT EXISTS support_performance_analytics_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(128) NOT NULL,
    dimension VARCHAR(32) NOT NULL, -- AGENT, TEAM, QUEUE, DEPARTMENT, COMPARISON
    target_entity_id VARCHAR(64),
    company_id VARCHAR(64),
    filter_params TEXT,
    execution_duration_ms BIGINT NOT NULL DEFAULT 0,
    client_ip VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_spae_event_id ON support_performance_analytics_audit_events (event_id);
CREATE INDEX IF NOT EXISTS idx_spae_user_id ON support_performance_analytics_audit_events (user_id);
CREATE INDEX IF NOT EXISTS idx_spae_dimension ON support_performance_analytics_audit_events (dimension);
CREATE INDEX IF NOT EXISTS idx_spae_company_id ON support_performance_analytics_audit_events (company_id);
CREATE INDEX IF NOT EXISTS idx_spae_created_at ON support_performance_analytics_audit_events (created_at DESC);

-- 3. INITIAL AUDIT RECORD BASELINE
INSERT INTO support_performance_analytics_audit_events (
    id, event_id, user_id, user_email, dimension, target_entity_id, company_id, filter_params, execution_duration_ms, client_ip, created_at
) VALUES (
    1, 'EVT-PERF-INIT-001', 1, 'admin@hyrrapp.com', 'SYSTEM', 'GLOBAL', NULL, 'preset=ALL_TIME', 15, '127.0.0.1', CURRENT_TIMESTAMP
) ON CONFLICT (event_id) DO NOTHING;

