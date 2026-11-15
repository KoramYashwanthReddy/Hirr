-- ==============================================================================================
-- HIRRAPP MODULE 108: RESILIENCE PATTERNS, TIMEOUTS, CIRCUIT BREAKERS & FAILURE ISOLATION
-- Phase 22: Reliability, Observability & Performance
-- Migration: V295_22
-- ==============================================================================================

-- 1. Support Resilience Policies Table
CREATE TABLE IF NOT EXISTS support_resilience_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    dependency_id VARCHAR(64) NOT NULL,
    operation_category VARCHAR(64) NOT NULL DEFAULT 'DEFAULT',
    connect_timeout_ms INT NOT NULL DEFAULT 1000,
    response_timeout_ms INT NOT NULL DEFAULT 2000,
    overall_deadline_ms INT NOT NULL DEFAULT 3500,
    retry_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    max_attempts INT NOT NULL DEFAULT 3,
    initial_backoff_ms INT NOT NULL DEFAULT 100,
    max_backoff_ms INT NOT NULL DEFAULT 1000,
    circuit_breaker_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    failure_rate_threshold DOUBLE PRECISION NOT NULL DEFAULT 50.0,
    slow_call_threshold_ms INT NOT NULL DEFAULT 1500,
    open_duration_seconds INT NOT NULL DEFAULT 30,
    half_open_permits INT NOT NULL DEFAULT 3,
    bulkhead_max_concurrent INT NOT NULL DEFAULT 25,
    fallback_strategy VARCHAR(64) NOT NULL DEFAULT 'FAIL_FAST',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(500),
    created_by VARCHAR(128) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_res_policy_id ON support_resilience_policies (policy_id);
CREATE INDEX IF NOT EXISTS idx_res_dependency_id ON support_resilience_policies (dependency_id);
CREATE INDEX IF NOT EXISTS idx_res_enabled ON support_resilience_policies (enabled);

-- 2. Support Resilience Circuit States Table
CREATE TABLE IF NOT EXISTS support_resilience_circuit_states (
    id BIGSERIAL PRIMARY KEY,
    dependency_id VARCHAR(64) NOT NULL UNIQUE,
    state VARCHAR(32) NOT NULL DEFAULT 'CLOSED',
    consecutive_failures INT NOT NULL DEFAULT 0,
    total_calls BIGINT NOT NULL DEFAULT 0,
    successful_calls BIGINT NOT NULL DEFAULT 0,
    failed_calls BIGINT NOT NULL DEFAULT 0,
    rejected_calls BIGINT NOT NULL DEFAULT 0,
    last_state_transition_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_failure_at TIMESTAMP WITH TIME ZONE,
    last_success_at TIMESTAMP WITH TIME ZONE,
    override_state VARCHAR(32),
    override_reason VARCHAR(500),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_res_circuit_dep ON support_resilience_circuit_states (dependency_id);
CREATE INDEX IF NOT EXISTS idx_res_circuit_state ON support_resilience_circuit_states (state);

-- 3. Support Resilience Events Table
CREATE TABLE IF NOT EXISTS support_resilience_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    dependency_id VARCHAR(64) NOT NULL,
    failure_type VARCHAR(64),
    duration_ms BIGINT,
    details VARCHAR(1000),
    correlation_id VARCHAR(64),
    actor VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_res_event_id ON support_resilience_events (event_id);
CREATE INDEX IF NOT EXISTS idx_res_event_dep ON support_resilience_events (dependency_id);
CREATE INDEX IF NOT EXISTS idx_res_event_type ON support_resilience_events (event_type);
CREATE INDEX IF NOT EXISTS idx_res_event_time ON support_resilience_events (created_at DESC);

-- Seed Baseline Resilience Policies
INSERT INTO support_resilience_policies 
(policy_id, dependency_id, operation_category, connect_timeout_ms, response_timeout_ms, overall_deadline_ms, retry_enabled, max_attempts, initial_backoff_ms, max_backoff_ms, circuit_breaker_enabled, failure_rate_threshold, slow_call_threshold_ms, open_duration_seconds, half_open_permits, bulkhead_max_concurrent, fallback_strategy, enabled, description)
VALUES
('POL-CORE-DEFAULT', 'hyrrapp-core', 'INTERNAL_SERVICE', 1000, 2000, 3500, true, 3, 100, 1000, true, 50.0, 1500, 30, 3, 30, 'FAIL_FAST', true, 'Core microservice general resilience policy'),
('POL-AUTH-STRICT', 'hyrrapp-auth', 'INTERNAL_AUTH', 800, 1500, 2500, false, 1, 0, 0, true, 40.0, 1000, 20, 2, 40, 'FAIL_FAST', true, 'Identity authority strict fail-fast non-retry policy'),
('POL-JOBS-WORKER', 'hyrrapp-jobs', 'INTERNAL_WORKER', 1500, 3000, 5000, true, 3, 200, 2000, true, 50.0, 2500, 45, 3, 20, 'QUEUED_DURABLE', true, 'Background worker asynchronous execution policy with durable queuing'),
('POL-SUPPORT-READ', 'hyrrapp-support', 'INTERNAL_SUPPORT', 1000, 2000, 3500, true, 2, 100, 1000, true, 50.0, 1500, 30, 3, 25, 'STALE_CACHE', true, 'Support workspace queries with graceful stale cache degradation'),
('POL-WEBHOOKS-OUT', 'external-webhooks', 'EXTERNAL_INTEGRATION', 1500, 3000, 6000, true, 3, 250, 2500, true, 60.0, 2000, 60, 2, 15, 'QUEUED_DURABLE', true, 'External integration webhooks outbound delivery policy'),
('POL-PAYMENT-FIN', 'payment-provider', 'EXTERNAL_FINANCIAL', 2000, 4000, 5000, false, 1, 0, 0, true, 30.0, 3000, 60, 2, 10, 'FAIL_FAST', true, 'Authoritative financial payment provider strict non-retry policy')
ON CONFLICT (policy_id) DO NOTHING;

-- Seed Circuit States
INSERT INTO support_resilience_circuit_states
(dependency_id, state, consecutive_failures, total_calls, successful_calls, failed_calls, rejected_calls)
VALUES
('hyrrapp-core', 'CLOSED', 0, 0, 0, 0, 0),
('hyrrapp-auth', 'CLOSED', 0, 0, 0, 0, 0),
('hyrrapp-jobs', 'CLOSED', 0, 0, 0, 0, 0),
('hyrrapp-support', 'CLOSED', 0, 0, 0, 0, 0),
('external-webhooks', 'CLOSED', 0, 0, 0, 0, 0),
('payment-provider', 'CLOSED', 0, 0, 0, 0, 0)
ON CONFLICT (dependency_id) DO NOTHING;

