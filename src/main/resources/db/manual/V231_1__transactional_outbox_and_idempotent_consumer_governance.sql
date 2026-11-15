-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V231.1
-- DOMAIN: RELIABLE_EVENT_DELIVERY_OUTBOX_AND_CONSUMER_IDEMPOTENCY
-- MODULE: 15 - Transactional Outbox, Idempotent Consumers & Reliable Event Delivery
-- AUTHOR: HirrApp Enterprise Architecture & Distributed Systems Team
-- ==============================================================================

-- 1. SUPPORT-SCOPED TRANSACTIONAL OUTBOX TABLE
CREATE TABLE IF NOT EXISTS support_outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    schema_version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(128) NOT NULL,
    tenant_id VARCHAR(128),
    payload TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 5,
    backoff_multiplier DOUBLE PRECISION NOT NULL DEFAULT 2.0,
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    available_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    failure_category VARCHAR(64) NOT NULL DEFAULT 'NONE',
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_soe_event_id ON support_outbox_events (event_id);
CREATE INDEX IF NOT EXISTS idx_soe_status_available ON support_outbox_events (status, available_at);
CREATE INDEX IF NOT EXISTS idx_soe_claim ON support_outbox_events (status, claim_until, available_at);
CREATE INDEX IF NOT EXISTS idx_soe_tenant_agg ON support_outbox_events (tenant_id, aggregate_type, aggregate_id);

-- 2. SUPPORT CONSUMER IDEMPOTENT INBOX TABLE
CREATE TABLE IF NOT EXISTS support_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL,
    consumer_name VARCHAR(128) NOT NULL,
    tenant_id VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'PROCESSED',
    attempt_count INTEGER NOT NULL DEFAULT 1,
    first_received_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    duplicate_count INTEGER NOT NULL DEFAULT 0,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_support_consumer_inbox UNIQUE (event_id, consumer_name)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sci_event_consumer ON support_consumer_inbox (event_id, consumer_name);
CREATE INDEX IF NOT EXISTS idx_sci_status ON support_consumer_inbox (status);
CREATE INDEX IF NOT EXISTS idx_sci_tenant_consumer ON support_consumer_inbox (tenant_id, consumer_name);

-- 3. DEAD-LETTER QUARANTINE LEDGER
CREATE TABLE IF NOT EXISTS support_dead_letter_events (
    id BIGSERIAL PRIMARY KEY,
    dead_letter_id VARCHAR(64) NOT NULL UNIQUE,
    event_id VARCHAR(128) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    source_component VARCHAR(128) NOT NULL,
    target_consumer VARCHAR(128),
    failure_category VARCHAR(64) NOT NULL,
    failure_reason VARCHAR(1000) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 5,
    payload TEXT NOT NULL,
    quarantined_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolution_action VARCHAR(64),
    resolved_by VARCHAR(128)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sdle_id ON support_dead_letter_events (dead_letter_id);
CREATE INDEX IF NOT EXISTS idx_sdle_event_id ON support_dead_letter_events (event_id);
CREATE INDEX IF NOT EXISTS idx_sdle_category ON support_dead_letter_events (failure_category);

