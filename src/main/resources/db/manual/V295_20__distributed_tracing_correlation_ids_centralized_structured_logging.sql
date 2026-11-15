-- ==============================================================================================
-- HIRRAPP MODULE 106: DISTRIBUTED TRACING, CORRELATION IDs & CENTRALIZED STRUCTURED LOGGING
-- Phase 22: Reliability, Observability & Performance
-- Migration: V295_20
-- ==============================================================================================

-- 1. Investigation Traces (Capturing diagnostic trace waterfalls & simulation snapshots)
CREATE TABLE IF NOT EXISTS support_observability_investigation_traces (
    id BIGSERIAL PRIMARY KEY,
    trace_id VARCHAR(64) NOT NULL,
    span_id VARCHAR(32) NOT NULL,
    parent_span_id VARCHAR(32),
    correlation_id VARCHAR(64) NOT NULL,
    service_name VARCHAR(128) NOT NULL DEFAULT 'hyrrapp-backend',
    operation_name VARCHAR(255) NOT NULL,
    span_kind VARCHAR(32) NOT NULL DEFAULT 'SERVER',
    status_code VARCHAR(32) NOT NULL DEFAULT 'OK',
    duration_ms BIGINT NOT NULL DEFAULT 0,
    attributes_json TEXT,
    events_json TEXT,
    recorded_by VARCHAR(255) DEFAULT 'system',
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_obs_trace_id ON support_observability_investigation_traces (trace_id);
CREATE INDEX IF NOT EXISTS idx_obs_correlation_id ON support_observability_investigation_traces (correlation_id);
CREATE INDEX IF NOT EXISTS idx_obs_operation_name ON support_observability_investigation_traces (operation_name);
CREATE INDEX IF NOT EXISTS idx_obs_recorded_at ON support_observability_investigation_traces (recorded_at DESC);

-- 2. Runtime Logging Level Overrides (Auditable dynamic logger configurations)
CREATE TABLE IF NOT EXISTS support_observability_logging_configs (
    id BIGSERIAL PRIMARY KEY,
    logger_name VARCHAR(255) NOT NULL UNIQUE,
    configured_level VARCHAR(32) NOT NULL DEFAULT 'INFO',
    effective_level VARCHAR(32) NOT NULL DEFAULT 'INFO',
    reason VARCHAR(500),
    updated_by VARCHAR(255) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_obs_logger_name ON support_observability_logging_configs (logger_name);

-- 3. Seed Baseline Logging Configurations
INSERT INTO support_observability_logging_configs (logger_name, configured_level, effective_level, reason, updated_by, updated_at)
VALUES 
    ('com.hyrrapp', 'INFO', 'INFO', 'Production core application baseline', 'system', CURRENT_TIMESTAMP),
    ('org.springframework.web', 'INFO', 'INFO', 'Web MVC routing baseline', 'system', CURRENT_TIMESTAMP),
    ('org.springframework.security', 'WARN', 'WARN', 'Security audit events only', 'system', CURRENT_TIMESTAMP),
    ('org.hibernate', 'WARN', 'WARN', 'Prevent SQL query parameter leakage', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (logger_name) DO UPDATE 
SET configured_level = EXCLUDED.configured_level,
    effective_level = EXCLUDED.effective_level,
    updated_at = CURRENT_TIMESTAMP;

-- 4. Seed Baseline Investigation Trace
INSERT INTO support_observability_investigation_traces (
    trace_id, span_id, parent_span_id, correlation_id, service_name, operation_name, span_kind, status_code, duration_ms, attributes_json, recorded_by, recorded_at
) VALUES (
    '4bf92f3577b34da6a3ce929d0e0e4736',
    '00f067aa0ba902b7',
    NULL,
    'corr-baseline-diag-001',
    'hyrrapp-backend',
    'HTTP GET /api/v1/support/observability/health',
    'SERVER',
    'OK',
    12,
    '{"http.method":"GET","http.route":"/api/v1/support/observability/health","http.status_code":"200","environment":"development"}',
    'system',
    CURRENT_TIMESTAMP
) ON CONFLICT DO NOTHING;

