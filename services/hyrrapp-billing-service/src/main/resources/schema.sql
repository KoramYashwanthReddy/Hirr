CREATE TABLE IF NOT EXISTS billing_plans (
    plan_code VARCHAR(32) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price_inr INT NOT NULL,
    billing_cycle VARCHAR(50) NOT NULL,
    job_posting_limit INT NOT NULL,
    featured_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    ai_matching_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL DEFAULT 1,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    trial_days INT NOT NULL DEFAULT 0
);

ALTER TABLE billing_plans ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 1;
ALTER TABLE billing_plans ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE billing_plans ADD COLUMN IF NOT EXISTS trial_days INT NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS company_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    plan_code VARCHAR(32) NOT NULL,
    plan_version INT NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL,
    current_period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    current_period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    trial_start TIMESTAMP WITHOUT TIME ZONE,
    trial_end TIMESTAMP WITHOUT TIME ZONE,
    cancel_requested_at TIMESTAMP WITHOUT TIME ZONE,
    cancel_effective_at TIMESTAMP WITHOUT TIME ZONE,
    cancellation_reason VARCHAR(512),
    billing_provider VARCHAR(64) DEFAULT 'MOCK',
    provider_customer_id VARCHAR(128),
    provider_subscription_id VARCHAR(128),
    provider_checkout_session_id VARCHAR(255),
    provider_checkout_url VARCHAR(1024),
    auto_renew BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS plan_version INT NOT NULL DEFAULT 1;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS trial_start TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS trial_end TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS cancel_requested_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS cancel_effective_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(512);
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS billing_provider VARCHAR(64) DEFAULT 'MOCK';
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS provider_customer_id VARCHAR(128);
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS provider_subscription_id VARCHAR(128);
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS provider_checkout_session_id VARCHAR(255);
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS provider_checkout_url VARCHAR(1024);
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS auto_renew BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE company_subscriptions ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_subscription_company ON company_subscriptions(company_id);
CREATE INDEX IF NOT EXISTS idx_subscription_status ON company_subscriptions(status);
CREATE INDEX IF NOT EXISTS idx_subscription_period_end ON company_subscriptions(current_period_end);
CREATE INDEX IF NOT EXISTS idx_subscription_provider ON company_subscriptions(billing_provider, provider_subscription_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_subscription_checkout_session ON company_subscriptions(provider_checkout_session_id) WHERE provider_checkout_session_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS subscription_lifecycle_history (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    previous_status VARCHAR(50),
    new_status VARCHAR(50) NOT NULL,
    transition_reason VARCHAR(512),
    actor_id VARCHAR(128),
    correlation_id VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sub_history_sub ON subscription_lifecycle_history(subscription_id);
CREATE INDEX IF NOT EXISTS idx_sub_history_company ON subscription_lifecycle_history(company_id);

CREATE TABLE IF NOT EXISTS billing_invoices (
    id BIGSERIAL PRIMARY KEY,
    invoice_number VARCHAR(128) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    subscription_id BIGINT,
    amount_inr INT NOT NULL,
    status VARCHAR(50) NOT NULL,
    paid_at TIMESTAMP WITHOUT TIME ZONE,
    receipt_url VARCHAR(512)
);

CREATE INDEX IF NOT EXISTS idx_invoice_company ON billing_invoices(company_id);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS subscription_id BIGINT;
CREATE UNIQUE INDEX IF NOT EXISTS idx_invoice_subscription ON billing_invoices(subscription_id) WHERE subscription_id IS NOT NULL;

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
CREATE UNIQUE INDEX IF NOT EXISTS idx_payment_provider_transaction ON payment_records(gateway_provider, transaction_id);

CREATE TABLE IF NOT EXISTS billing_outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL UNIQUE,
    event_type VARCHAR(100) NOT NULL,
    aggregate_id VARCHAR(255) NOT NULL,
    tenant_id BIGINT,
    payload TEXT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_billing_outbox_status ON billing_outbox_events(status);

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
