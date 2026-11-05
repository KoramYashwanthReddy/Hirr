-- Module 22: Multi-Provider Failover, Bounce/Complaint Webhook Events & Recipient Suppression Lists
CREATE INDEX IF NOT EXISTS idx_deliv_rec_prov_msg_id ON notification_delivery_records (provider_message_id);

CREATE TABLE IF NOT EXISTS email_recipient_suppressions (
    id BIGSERIAL PRIMARY KEY,
    recipient_hash VARCHAR(64) NOT NULL,
    masked_recipient VARCHAR(120) NOT NULL,
    scope_type VARCHAR(30) NOT NULL DEFAULT 'GLOBAL',
    tenant_id BIGINT,
    communication_purpose VARCHAR(60),
    reason VARCHAR(60) NOT NULL,
    bounce_category VARCHAR(60),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    provider_id VARCHAR(60),
    source_event_id VARCHAR(120),
    soft_bounce_count INT NOT NULL DEFAULT 0,
    created_by VARCHAR(120),
    unsuppressed_by VARCHAR(120),
    unsuppressed_reason VARCHAR(500),
    unsuppressed_at TIMESTAMP WITHOUT TIME ZONE,
    correlation_id VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lock_version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_email_supp_hash_status ON email_recipient_suppressions (recipient_hash, status);
CREATE INDEX IF NOT EXISTS idx_email_supp_tenant_status ON email_recipient_suppressions (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_email_supp_reason ON email_recipient_suppressions (reason, status);

CREATE TABLE IF NOT EXISTS email_delivery_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    provider_id VARCHAR(60) NOT NULL,
    provider_event_id VARCHAR(150) NOT NULL,
    provider_message_id VARCHAR(150),
    delivery_record_id BIGINT,
    tenant_id BIGINT,
    event_type VARCHAR(40) NOT NULL,
    bounce_classification VARCHAR(60),
    processing_outcome VARCHAR(40) NOT NULL,
    diagnostic_summary VARCHAR(500),
    payload_sha256 VARCHAR(64),
    provider_timestamp BIGINT,
    processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    correlation_id VARCHAR(120),
    CONSTRAINT uk_deliv_webhook_prov_evt UNIQUE (provider_id, provider_event_id)
);

CREATE INDEX IF NOT EXISTS idx_deliv_webhook_msg_id ON email_delivery_webhook_events (provider_message_id);
CREATE INDEX IF NOT EXISTS idx_deliv_webhook_rec_id ON email_delivery_webhook_events (delivery_record_id);

