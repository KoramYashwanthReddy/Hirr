-- V295_8: Module 94 - External Integration Service, Webhooks & Integration Contract Governance

CREATE TABLE IF NOT EXISTS support_external_integrations (
    integration_id VARCHAR(64) PRIMARY KEY,
    integration_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    integration_type VARCHAR(32) NOT NULL DEFAULT 'OUTBOUND_WEBHOOK',
    owner_type VARCHAR(32) NOT NULL DEFAULT 'COMPANY',
    tenant_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    secret_hash VARCHAR(128) NOT NULL,
    signing_secret_masked VARCHAR(64) NOT NULL,
    contract_versions VARCHAR(64) NOT NULL DEFAULT '1.0',
    rate_limit_per_minute INT NOT NULL DEFAULT 120,
    last_successful_delivery_at TIMESTAMP WITH TIME ZONE,
    last_failed_delivery_at TIMESTAMP WITH TIME ZONE,
    consecutive_failures INT NOT NULL DEFAULT 0,
    revoked_at TIMESTAMP WITH TIME ZONE,
    revoked_by VARCHAR(100),
    revocation_reason VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_sei_tenant ON support_external_integrations(tenant_id);
CREATE INDEX IF NOT EXISTS idx_sei_status ON support_external_integrations(status);
CREATE INDEX IF NOT EXISTS idx_sei_type ON support_external_integrations(integration_type);

CREATE TABLE IF NOT EXISTS support_webhook_subscriptions (
    subscription_id VARCHAR(64) PRIMARY KEY,
    integration_id VARCHAR(64) NOT NULL REFERENCES support_external_integrations(integration_id) ON DELETE CASCADE,
    destination_url VARCHAR(1000) NOT NULL,
    selected_event_types TEXT NOT NULL,
    contract_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sws_integration ON support_webhook_subscriptions(integration_id);
CREATE INDEX IF NOT EXISTS idx_sws_status ON support_webhook_subscriptions(status);

CREATE TABLE IF NOT EXISTS support_webhook_deliveries (
    delivery_id VARCHAR(64) PRIMARY KEY,
    subscription_id VARCHAR(64) NOT NULL REFERENCES support_webhook_subscriptions(subscription_id) ON DELETE CASCADE,
    integration_id VARCHAR(64) NOT NULL REFERENCES support_external_integrations(integration_id) ON DELETE CASCADE,
    event_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    contract_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    destination_url VARCHAR(1000) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    http_status_code INT,
    response_duration_ms BIGINT,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    error_category VARCHAR(64),
    safe_error_summary VARCHAR(500),
    delivered_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_swd_status ON support_webhook_deliveries(status);
CREATE INDEX IF NOT EXISTS idx_swd_integration ON support_webhook_deliveries(integration_id);
CREATE INDEX IF NOT EXISTS idx_swd_event ON support_webhook_deliveries(event_id);

CREATE TABLE IF NOT EXISTS support_inbound_webhook_records (
    record_id VARCHAR(64) PRIMARY KEY,
    integration_id VARCHAR(64) NOT NULL REFERENCES support_external_integrations(integration_id) ON DELETE CASCADE,
    event_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    contract_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    idempotency_key VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PROCESSED',
    rejection_reason VARCHAR(255),
    payload_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_inbound_idempotency UNIQUE (integration_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_siwr_integration ON support_inbound_webhook_records(integration_id);

CREATE TABLE IF NOT EXISTS support_integration_audit_events (
    audit_id VARCHAR(64) PRIMARY KEY,
    action VARCHAR(64) NOT NULL,
    integration_id VARCHAR(64) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    details TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_siae_integration ON support_integration_audit_events(integration_id);

-- Seed Initial Support Integration
INSERT INTO support_external_integrations (
    integration_id, integration_key, name, description, integration_type, owner_type, tenant_id,
    status, secret_hash, signing_secret_masked, contract_versions, rate_limit_per_minute, created_by
) VALUES
('INT-DEFAULT-SUPPORT', 'INT-KEY-SUPPORT-01', 'Enterprise SIEM & Event Bus Integration',
 'Outbound webhook publisher for support events, ticket transitions, and SLA alerts.',
 'OUTBOUND_WEBHOOK', 'PLATFORM', NULL, 'ACTIVE',
 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'whsec_99a8************************', '1.0', 120, 'SYSTEM')
ON CONFLICT (integration_key) DO NOTHING;

INSERT INTO support_webhook_subscriptions (
    subscription_id, integration_id, destination_url, selected_event_types, contract_version, status
) VALUES
('SUB-DEFAULT-01', 'INT-DEFAULT-SUPPORT', 'https://events.example.com/hyrrapp/webhooks',
 '["TICKET_CREATED","TICKET_STATUS_CHANGED","TICKET_RESOLVED","INCIDENT_DECLARED"]', '1.0', 'ACTIVE')
ON CONFLICT (subscription_id) DO NOTHING;

