-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V295.12
-- DOMAIN: SLA_RESOLUTION_ESCALATION_CUSTOMER_EXPERIENCE_INTELLIGENCE
-- MODULE: 98 - SLA, Resolution, Escalation & Customer Experience Intelligence
-- PHASE: 20 - Analytics & Business Intelligence
-- AUTHOR: HirrApp Enterprise Architecture & Analytics Team
-- ==============================================================================

-- 1. QUERY OPTIMIZATION INDEXES
CREATE INDEX IF NOT EXISTS idx_st_sla_comp ON support_tickets (company_id, resolved_at DESC, status);
CREATE INDEX IF NOT EXISTS idx_st_escalation_status ON support_tickets (status, priority);

-- 2. INTELLIGENCE ANALYTICS AUDIT EVENTS TABLE
CREATE TABLE IF NOT EXISTS support_intelligence_analytics_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(128) NOT NULL,
    domain VARCHAR(32) NOT NULL, -- SLA, RESOLUTION, ESCALATION, CSAT, CROSS_DOMAIN
    company_id VARCHAR(64),
    filter_params TEXT,
    execution_duration_ms BIGINT NOT NULL DEFAULT 0,
    client_ip VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_siae_event_id ON support_intelligence_analytics_audit_events (event_id);
CREATE INDEX IF NOT EXISTS idx_siae_user_id ON support_intelligence_analytics_audit_events (user_id);
CREATE INDEX IF NOT EXISTS idx_siae_domain ON support_intelligence_analytics_audit_events (domain);
CREATE INDEX IF NOT EXISTS idx_siae_company_id ON support_intelligence_analytics_audit_events (company_id);
CREATE INDEX IF NOT EXISTS idx_siae_created_at ON support_intelligence_analytics_audit_events (created_at DESC);

-- 3. BASELINE AUDIT SEED
INSERT INTO support_intelligence_analytics_audit_events (
    id, event_id, user_id, user_email, domain, company_id, filter_params, execution_duration_ms, client_ip, created_at
) VALUES (
    1, 'EVT-INTEL-INIT-001', 1, 'admin@hyrrapp.com', 'SLA', NULL, 'preset=LAST_30_DAYS', 12, '127.0.0.1', CURRENT_TIMESTAMP
) ON CONFLICT (event_id) DO NOTHING;

