-- V72_2__external_integrations_and_inbound_webhooks.sql
-- Module 32: External Integrations and Webhook Management (Inbound Webhook Ledger & Idempotency)

CREATE TABLE IF NOT EXISTS inbound_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL,
    provider VARCHAR(64) NOT NULL,
    tenant_id VARCHAR(64),
    instance_id BIGINT,
    event_type VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'RECEIVED',
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    payload_summary VARCHAR(2000),
    error_message VARCHAR(500),
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP
);

-- Unique constraint for provider event deduplication (idempotency)
CREATE UNIQUE INDEX IF NOT EXISTS uq_inbound_webhook_provider_event 
    ON inbound_webhook_events (provider, event_id);

-- Operational indexes for query performance and tenant isolation
CREATE INDEX IF NOT EXISTS idx_inbound_webhook_tenant 
    ON inbound_webhook_events (tenant_id);

CREATE INDEX IF NOT EXISTS idx_inbound_webhook_status 
    ON inbound_webhook_events (status);

CREATE INDEX IF NOT EXISTS idx_inbound_webhook_received_at 
    ON inbound_webhook_events (received_at DESC);

CREATE INDEX IF NOT EXISTS idx_inbound_webhook_provider 
    ON inbound_webhook_events (provider);
