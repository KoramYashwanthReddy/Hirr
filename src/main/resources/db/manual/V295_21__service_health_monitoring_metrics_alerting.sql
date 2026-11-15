-- ==============================================================================================
-- HIRRAPP MODULE 107: SERVICE HEALTH MONITORING, METRICS, ALERTING & OPERATIONAL DASHBOARDS
-- Phase 22: Reliability, Observability & Performance
-- Migration: V295_21
-- ==============================================================================================

-- 1. Monitored Services Registry
CREATE TABLE IF NOT EXISTS support_monitored_services (
    id BIGSERIAL PRIMARY KEY,
    service_id VARCHAR(64) NOT NULL UNIQUE,
    service_name VARCHAR(128) NOT NULL,
    service_type VARCHAR(64) NOT NULL DEFAULT 'INTERNAL_SERVICE',
    environment VARCHAR(32) NOT NULL DEFAULT 'production',
    version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    health_status VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    readiness_status VARCHAR(32) NOT NULL DEFAULT 'READY',
    liveness_status VARCHAR(32) NOT NULL DEFAULT 'ALIVE',
    consecutive_failures INT NOT NULL DEFAULT 0,
    dependency_summary TEXT,
    last_check_at TIMESTAMP WITH TIME ZONE,
    last_failure_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mon_service_id ON support_monitored_services (service_id);
CREATE INDEX IF NOT EXISTS idx_mon_health_status ON support_monitored_services (health_status);
CREATE INDEX IF NOT EXISTS idx_mon_environment ON support_monitored_services (environment);

-- 2. Configurable Alert Rules
CREATE TABLE IF NOT EXISTS support_alert_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(64) NOT NULL UNIQUE,
    rule_name VARCHAR(128) NOT NULL,
    description VARCHAR(500),
    service_id VARCHAR(64) NOT NULL,
    metric_name VARCHAR(128) NOT NULL,
    operator VARCHAR(8) NOT NULL DEFAULT '>',
    threshold DOUBLE PRECISION NOT NULL,
    evaluation_window_seconds INT NOT NULL DEFAULT 120,
    consecutive_failures_required INT NOT NULL DEFAULT 1,
    severity VARCHAR(32) NOT NULL DEFAULT 'SEV_2_MAJOR',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    runbook_url VARCHAR(255),
    created_by VARCHAR(128) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rule_id ON support_alert_rules (rule_id);
CREATE INDEX IF NOT EXISTS idx_rule_service_id ON support_alert_rules (service_id);
CREATE INDEX IF NOT EXISTS idx_rule_metric_name ON support_alert_rules (metric_name);
CREATE INDEX IF NOT EXISTS idx_rule_severity ON support_alert_rules (severity);

-- 3. Alert Incidents & Deduplicated Occurrences
CREATE TABLE IF NOT EXISTS support_alert_occurrences (
    id BIGSERIAL PRIMARY KEY,
    alert_id VARCHAR(64) NOT NULL UNIQUE,
    rule_id VARCHAR(64) NOT NULL,
    fingerprint VARCHAR(128) NOT NULL UNIQUE,
    service_id VARCHAR(64) NOT NULL,
    metric_name VARCHAR(128) NOT NULL,
    severity VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'FIRING',
    current_value DOUBLE PRECISION NOT NULL,
    threshold_value DOUBLE PRECISION NOT NULL,
    summary VARCHAR(500) NOT NULL,
    occurrence_count INT NOT NULL DEFAULT 1,
    first_triggered_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_triggered_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMP WITH TIME ZONE,
    acknowledged_by VARCHAR(128),
    acknowledgement_note VARCHAR(1000),
    resolved_at TIMESTAMP WITH TIME ZONE,
    resolved_by VARCHAR(128),
    resolution_reason VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_alert_id ON support_alert_occurrences (alert_id);
CREATE INDEX IF NOT EXISTS idx_alert_fingerprint ON support_alert_occurrences (fingerprint);
CREATE INDEX IF NOT EXISTS idx_alert_service_id ON support_alert_occurrences (service_id);
CREATE INDEX IF NOT EXISTS idx_alert_status ON support_alert_occurrences (status);
CREATE INDEX IF NOT EXISTS idx_alert_severity ON support_alert_occurrences (severity);

-- 4. Alert Lifecycle Audit Events
CREATE TABLE IF NOT EXISTS support_alert_lifecycle_events (
    id BIGSERIAL PRIMARY KEY,
    alert_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    actor VARCHAR(128) NOT NULL,
    note VARCHAR(1000),
    metric_value DOUBLE PRECISION,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_event_alert_id ON support_alert_lifecycle_events (alert_id);
CREATE INDEX IF NOT EXISTS idx_event_created_at ON support_alert_lifecycle_events (created_at DESC);

-- 5. Baseline Monitored Services Seed
INSERT INTO support_monitored_services (
    service_id, service_name, service_type, environment, version, health_status, readiness_status, liveness_status, consecutive_failures, dependency_summary, last_check_at, updated_at
) VALUES 
    ('hyrrapp-core', 'HirrApp Core Platform', 'MODULAR_MONOLITH', 'production', '1.0.0', 'HEALTHY', 'READY', 'ALIVE', 0, 'PostgreSQL: UP; Redis: REDIS_CONNECTED; HikariCP: 25% utilization', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('hyrrapp-auth', 'Authentication & Identity', 'INTERNAL_SERVICE', 'production', '1.0.0', 'HEALTHY', 'READY', 'ALIVE', 0, 'OAuth Providers: READY; JWT Verification: OPERATIONAL', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('hyrrapp-jobs', 'Recruitment & Job Engine', 'INTERNAL_SERVICE', 'production', '1.0.0', 'HEALTHY', 'READY', 'ALIVE', 0, 'PostgreSQL: UP; Indexing Queue: EMPTY', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('hyrrapp-billing', 'Subscription & Billing Subsystem', 'INTERNAL_SERVICE', 'production', '1.0.0', 'HEALTHY', 'READY', 'ALIVE', 0, 'Razorpay Gateway: CONNECTED; Webhook Nonce Engine: READY', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('hyrrapp-support', 'Enterprise Support & Escalations', 'INTERNAL_SERVICE', 'production', '1.0.0', 'HEALTHY', 'READY', 'ALIVE', 0, 'PostgreSQL: UP; SLA Clock: ACTIVE; Notification Outbox: 0 lag', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (service_id) DO NOTHING;

-- 6. Baseline Alert Rules Seed
INSERT INTO support_alert_rules (
    rule_id, rule_name, description, service_id, metric_name, operator, threshold, evaluation_window_seconds, consecutive_failures_required, severity, enabled, runbook_url, created_by, updated_by
) VALUES 
    ('RULE-SLO-FAST-BURN', 'Critical SLO Error Budget Burn', 'Error budget consuming > 2% per hour', 'hyrrapp-core', 'hyrrapp_slo_error_budget_burn_rate', '>', 14.4, 120, 1, 'SEV_1_CRITICAL', TRUE, 'docs/runbooks/slo-burn.md', 'system', 'system'),
    ('RULE-DB-POOL-SATURATION', 'HikariCP Pool High Saturation', 'Database pool utilization exceeding 85%', 'hyrrapp-core', 'hyrrapp_db_pool_utilization_percent', '>', 85.0, 120, 2, 'SEV_1_CRITICAL', TRUE, 'docs/runbooks/db-pool.md', 'system', 'system'),
    ('RULE-P95-LATENCY-DEGRADED', 'HTTP P95 Latency High', '95th percentile request latency exceeding 500ms', 'hyrrapp-core', 'hyrrapp_http_p95_latency_ms', '>', 500.0, 300, 3, 'SEV_2_MAJOR', TRUE, 'docs/runbooks/latency.md', 'system', 'system'),
    ('RULE-OUTBOX-LAG-HIGH', 'Transactional Outbox Queue Lag', 'Pending outbox events pending dispatch > 100', 'hyrrapp-support', 'outbox_events_lag', '>', 100.0, 180, 2, 'SEV_2_MAJOR', TRUE, 'docs/runbooks/outbox-lag.md', 'system', 'system')
ON CONFLICT (rule_id) DO NOTHING;

