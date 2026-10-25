CREATE TABLE IF NOT EXISTS billing_plans (
    plan_code VARCHAR(32) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price_inr INT NOT NULL,
    billing_cycle VARCHAR(50) NOT NULL,
    job_posting_limit INT NOT NULL,
    featured_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    ai_matching_allowed BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS company_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    plan_code VARCHAR(32) NOT NULL,
    status VARCHAR(50) NOT NULL,
    current_period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    current_period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_subscription_company ON company_subscriptions(company_id);
CREATE INDEX IF NOT EXISTS idx_subscription_status ON company_subscriptions(status);

CREATE TABLE IF NOT EXISTS billing_invoices (
    id BIGSERIAL PRIMARY KEY,
    invoice_number VARCHAR(128) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    amount_inr INT NOT NULL,
    status VARCHAR(50) NOT NULL,
    paid_at TIMESTAMP WITHOUT TIME ZONE,
    receipt_url VARCHAR(512)
);

CREATE INDEX IF NOT EXISTS idx_invoice_company ON billing_invoices(company_id);

CREATE TABLE IF NOT EXISTS payment_records (
    id BIGSERIAL PRIMARY KEY,
    transaction_id VARCHAR(255) NOT NULL,
    company_id BIGINT NOT NULL,
    amount_inr INT NOT NULL,
    gateway_provider VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_payment_company ON payment_records(company_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_payment_idempotency ON payment_records(idempotency_key);

-- Module 21: Service-Owned Consumer Inbox for Billing Service
CREATE TABLE IF NOT EXISTS billing_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    event_type VARCHAR(100),
    event_version INT DEFAULT 1,
    topic VARCHAR(200),
    partition_id INT,
    kafka_offset BIGINT,
    message_key VARCHAR(255),
    aggregate_id VARCHAR(255),
    aggregate_version BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RECEIVED',
    attempt_count INT DEFAULT 1,
    processing_started_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_until TIMESTAMP WITHOUT TIME ZONE,
    last_error TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_billing_inbox_event_consumer UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_billing_inbox_event ON billing_consumer_inbox (event_id);
CREATE INDEX IF NOT EXISTS idx_billing_inbox_consumer_status ON billing_consumer_inbox (consumer_name, status);
CREATE INDEX IF NOT EXISTS idx_billing_inbox_agg_seq ON billing_consumer_inbox (consumer_name, aggregate_id, aggregate_version);
