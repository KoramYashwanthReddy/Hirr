-- =============================================================================
-- HirrApp Unified Search Platform (HUSP) — Module 72
-- Saved Searches and Automated Search Alerts
-- Migration: V137_1__saved_searches_and_automated_search_alerts.sql
-- =============================================================================

-- 1. Authoritative Saved Searches Table
CREATE TABLE IF NOT EXISTS search_saved_searches (
    id BIGSERIAL PRIMARY KEY,
    search_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    owner_user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    query_text VARCHAR(500),
    query_definition_json TEXT NOT NULL,
    schema_version INT NOT NULL DEFAULT 1,
    alert_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    alert_frequency VARCHAR(50) NOT NULL DEFAULT 'DAILY', -- EVERY_15_MINUTES, HOURLY, DAILY, WEEKLY
    notification_channel VARCHAR(50) NOT NULL DEFAULT 'IN_APP_AND_EMAIL', -- IN_APP_AND_EMAIL, IN_APP_ONLY, EMAIL_ONLY
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, PAUSED, DISABLED
    last_executed_at TIMESTAMP,
    last_notified_at TIMESTAMP,
    next_execution_at TIMESTAMP,
    last_result_count INT NOT NULL DEFAULT 0,
    last_new_result_count INT NOT NULL DEFAULT 0,
    execution_count INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_saved_searches_owner_domain ON search_saved_searches (owner_user_id, domain);
CREATE INDEX IF NOT EXISTS idx_saved_searches_alert_status ON search_saved_searches (alert_enabled, status, next_execution_at);
CREATE INDEX IF NOT EXISTS idx_saved_searches_tenant ON search_saved_searches (tenant_id, owner_user_id);

-- 2. Delivered Results Audit Ledger for Reliable Deduplication
CREATE TABLE IF NOT EXISTS search_alert_deliveries (
    id BIGSERIAL PRIMARY KEY,
    saved_search_id BIGINT NOT NULL,
    result_id VARCHAR(128) NOT NULL,
    result_type VARCHAR(50) NOT NULL,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    delivered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notification_id BIGINT
);

CREATE INDEX IF NOT EXISTS idx_alert_deliveries_search_result ON search_alert_deliveries (saved_search_id, result_id);
CREATE INDEX IF NOT EXISTS idx_alert_deliveries_user ON search_alert_deliveries (user_id);
CREATE INDEX IF NOT EXISTS idx_alert_deliveries_search_delivered ON search_alert_deliveries (saved_search_id, delivered_at);

-- 3. Alert Execution History & Audit Log
CREATE TABLE IF NOT EXISTS search_alert_execution_history (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(64) NOT NULL UNIQUE,
    saved_search_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING', -- PENDING, RUNNING, COMPLETED, COMPLETED_WITH_ERRORS, FAILED, SKIPPED, CANCELLED
    total_matches INT NOT NULL DEFAULT 0,
    new_matches_count INT NOT NULL DEFAULT 0,
    notification_status VARCHAR(50) NOT NULL DEFAULT 'NOT_SENT', -- SENT, NOT_SENT, FAILED, SKIPPED
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_alert_hist_search_started ON search_alert_execution_history (saved_search_id, started_at);
CREATE INDEX IF NOT EXISTS idx_alert_hist_user ON search_alert_execution_history (user_id);
CREATE INDEX IF NOT EXISTS idx_alert_hist_status ON search_alert_execution_history (status);

