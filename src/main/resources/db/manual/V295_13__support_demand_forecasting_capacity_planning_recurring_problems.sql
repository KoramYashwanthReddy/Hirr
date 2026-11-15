-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V295.13
-- DOMAIN: SUPPORT_DEMAND_FORECASTING_CAPACITY_PLANNING_RECURRING_PROBLEMS
-- MODULE: 99 - Support Demand Forecasting, Capacity Planning & Recurring Problem Analytics
-- PHASE: 20 - Analytics & Business Intelligence
-- AUTHOR: HirrApp Enterprise Architecture & Analytics Team
-- ==============================================================================

-- 1. QUERY OPTIMIZATION INDEXES FOR HISTORICAL TIME SERIES
CREATE INDEX IF NOT EXISTS idx_st_forecast_created ON support_tickets (company_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_forecast_cat_prio ON support_tickets (category_name, priority, created_at DESC);

-- 2. FORECASTING & CAPACITY AUDIT EVENTS TABLE
CREATE TABLE IF NOT EXISTS support_forecasting_capacity_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(128) NOT NULL,
    domain VARCHAR(32) NOT NULL, -- DEMAND_FORECAST, CAPACITY_PLANNING, RECURRING_PROBLEMS
    action VARCHAR(32) NOT NULL, -- FORECAST_QUERY, SCENARIO_SIMULATION, CANDIDATE_REVIEW
    company_id VARCHAR(64),
    filter_params TEXT,
    execution_duration_ms BIGINT NOT NULL DEFAULT 0,
    client_ip VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sfcae_event_id ON support_forecasting_capacity_audit_events (event_id);
CREATE INDEX IF NOT EXISTS idx_sfcae_user_id ON support_forecasting_capacity_audit_events (user_id);
CREATE INDEX IF NOT EXISTS idx_sfcae_domain ON support_forecasting_capacity_audit_events (domain);
CREATE INDEX IF NOT EXISTS idx_sfcae_company_id ON support_forecasting_capacity_audit_events (company_id);
CREATE INDEX IF NOT EXISTS idx_sfcae_created_at ON support_forecasting_capacity_audit_events (created_at DESC);

-- 3. CANDIDATE PROBLEM REVIEW DECISIONS TABLE
CREATE TABLE IF NOT EXISTS support_candidate_problem_reviews (
    id BIGSERIAL PRIMARY KEY,
    candidate_key VARCHAR(128) NOT NULL,
    company_id VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    action VARCHAR(32) NOT NULL, -- CONFIRMED, REJECTED
    reviewed_by_id BIGINT NOT NULL,
    reviewed_by_email VARCHAR(128) NOT NULL,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_scpr_key_company UNIQUE (candidate_key, company_id)
);

CREATE INDEX IF NOT EXISTS idx_scpr_candidate_key ON support_candidate_problem_reviews (candidate_key);
CREATE INDEX IF NOT EXISTS idx_scpr_company_id ON support_candidate_problem_reviews (company_id);
CREATE INDEX IF NOT EXISTS idx_scpr_action ON support_candidate_problem_reviews (action);

-- 4. BASELINE AUDIT SEED
INSERT INTO support_forecasting_capacity_audit_events (
    id, event_id, user_id, user_email, domain, action, company_id, filter_params, execution_duration_ms, client_ip, created_at
) VALUES (
    1, 'EVT-FCST-INIT-001', 1, 'admin@hyrrapp.com', 'DEMAND_FORECAST', 'FORECAST_QUERY', NULL, 'horizon=14&method=MOVING_AVERAGE', 15, '127.0.0.1', CURRENT_TIMESTAMP
) ON CONFLICT (event_id) DO NOTHING;

