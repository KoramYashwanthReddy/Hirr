-- =========================================================================
-- V256_1__communication_delivery_tracking_and_failure_recovery.sql
-- Module 45: Communication Delivery Tracking, Retry Policies & Failure Recovery
-- Phase 9: Omnichannel Communication Services
-- =========================================================================

CREATE TABLE IF NOT EXISTS support_communication_deliveries (
    id VARCHAR(64) PRIMARY KEY,
    communication_id VARCHAR(128) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    ticket_reference VARCHAR(64),
    recipient VARCHAR(255),
    status VARCHAR(32) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    last_attempt_at TIMESTAMP WITH TIME ZONE,
    last_failure_classification VARCHAR(64),
    last_error_message VARCHAR(1024),
    provider_reference VARCHAR(128),
    provider_idempotency_key VARCHAR(128),
    tenant_id VARCHAR(64) DEFAULT 'global',
    correlation_id VARCHAR(128),
    recovery_reason VARCHAR(512),
    recovered_by VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE TABLE IF NOT EXISTS support_delivery_attempts (
    id VARCHAR(64) PRIMARY KEY,
    delivery_id VARCHAR(64) NOT NULL REFERENCES support_communication_deliveries(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    outcome_state VARCHAR(32) NOT NULL,
    failure_classification VARCHAR(64),
    sanitized_diagnostics VARCHAR(1024),
    provider_response_code VARCHAR(64),
    correlation_id VARCHAR(128)
);

CREATE TABLE IF NOT EXISTS support_delivery_retry_policies (
    id VARCHAR(64) PRIMARY KEY,
    channel VARCHAR(32) NOT NULL UNIQUE,
    max_attempts INT NOT NULL DEFAULT 3,
    initial_delay_ms BIGINT NOT NULL DEFAULT 1000,
    multiplier DOUBLE PRECISION NOT NULL DEFAULT 2.0,
    max_delay_ms BIGINT NOT NULL DEFAULT 30000,
    jitter_enabled BOOLEAN NOT NULL DEFAULT true,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_scd_status ON support_communication_deliveries(status);
CREATE INDEX IF NOT EXISTS idx_scd_channel ON support_communication_deliveries(channel);
CREATE INDEX IF NOT EXISTS idx_scd_next_retry ON support_communication_deliveries(next_retry_at);
CREATE INDEX IF NOT EXISTS idx_scd_ticket ON support_communication_deliveries(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_scd_idemp ON support_communication_deliveries(provider_idempotency_key);
CREATE INDEX IF NOT EXISTS idx_sda_delivery_id ON support_delivery_attempts(delivery_id);

-- Seed Retry Policies
INSERT INTO support_delivery_retry_policies (id, channel, max_attempts, initial_delay_ms, multiplier, max_delay_ms, jitter_enabled, updated_at)
VALUES
    ('POL-EMAIL', 'EMAIL', 4, 1000, 2.0, 60000, true, CURRENT_TIMESTAMP),
    ('POL-IN_APP', 'IN_APP', 3, 500, 2.0, 15000, true, CURRENT_TIMESTAMP),
    ('POL-LIVE_CHAT', 'LIVE_CHAT', 3, 250, 2.0, 5000, false, CURRENT_TIMESTAMP)
ON CONFLICT (channel) DO NOTHING;

-- Seed Sample Delivery Tracking Records
INSERT INTO support_communication_deliveries (
    id, communication_id, channel, ticket_reference, recipient, status, attempt_count, max_attempts,
    provider_reference, provider_idempotency_key, tenant_id, correlation_id, created_at, completed_at
) VALUES (
    'CDEL-9001-EML', 'MSG-9001', 'EMAIL', 'TCK-4001', 'sarah.connor@example.com', 'DELIVERED', 1, 4,
    'SES-MSG-77491', 'IDEMP-EML-MSG-9001', 'global', 'CORR-DEL-9001', CURRENT_TIMESTAMP - INTERVAL '1 hour', CURRENT_TIMESTAMP - INTERVAL '59 minutes'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_communication_deliveries (
    id, communication_id, channel, ticket_reference, recipient, status, attempt_count, max_attempts,
    next_retry_at, last_attempt_at, last_failure_classification, last_error_message, provider_idempotency_key,
    tenant_id, correlation_id, created_at
) VALUES (
    'CDEL-9002-EML', 'MSG-9002', 'EMAIL', 'TCK-4002', 'alex.chen@example.com', 'RETRY_SCHEDULED', 2, 4,
    CURRENT_TIMESTAMP + INTERVAL '2 minutes', CURRENT_TIMESTAMP - INTERVAL '1 minute', 'PROVIDER_THROTTLED',
    'HTTP 429 Too Many Requests - Provider rate limit exceeded', 'IDEMP-EML-MSG-9002', 'global', 'CORR-DEL-9002',
    CURRENT_TIMESTAMP - INTERVAL '5 minutes'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_communication_deliveries (
    id, communication_id, channel, ticket_reference, recipient, status, attempt_count, max_attempts,
    last_attempt_at, last_failure_classification, last_error_message, provider_idempotency_key,
    tenant_id, correlation_id, created_at
) VALUES (
    'CDEL-9003-CHT', 'CHAT-MSG-3001', 'LIVE_CHAT', 'TCK-4003', 'elena.rostova@example.com', 'DEAD_LETTERED', 3, 3,
    CURRENT_TIMESTAMP - INTERVAL '10 minutes', 'SESSION_EXPIRED', 'Chat WebSocket connection closed - Handshake expired',
    'IDEMP-CHT-MSG-3001', 'global', 'CORR-DEL-9003', CURRENT_TIMESTAMP - INTERVAL '15 minutes'
) ON CONFLICT (id) DO NOTHING;

