-- =============================================================================
-- Module 128 — Financial Transaction Integrity, Idempotency & Reconciliation Management
-- Phase 26 — Continuous Compliance, Automated Auditing & Enterprise Governance
-- Flyway Database Migration: V295_42
-- =============================================================================

-- 1. Financial Transactions
CREATE TABLE IF NOT EXISTS app_financial_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_reference VARCHAR(64) UNIQUE NOT NULL,
    business_operation_id VARCHAR(64) NOT NULL,
    user_id BIGINT,
    company_id BIGINT,
    subscription_reference VARCHAR(64),
    provider VARCHAR(64) NOT NULL DEFAULT 'RAZORPAY',
    provider_order_id VARCHAR(128),
    provider_payment_id VARCHAR(128),
    amount NUMERIC(14, 4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    transaction_type VARCHAR(32) NOT NULL DEFAULT 'PAYMENT',
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    reconciliation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    idempotency_key VARCHAR(128),
    refunded_amount NUMERIC(14, 4) NOT NULL DEFAULT 0.0000,
    failure_reason TEXT,
    entitlement_applied BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_app_fin_tx_ref ON app_financial_transactions(transaction_reference);
CREATE INDEX IF NOT EXISTS idx_app_fin_tx_status ON app_financial_transactions(status);
CREATE INDEX IF NOT EXISTS idx_app_fin_tx_provider ON app_financial_transactions(provider_payment_id);
CREATE INDEX IF NOT EXISTS idx_app_fin_tx_company ON app_financial_transactions(company_id);
CREATE INDEX IF NOT EXISTS idx_app_fin_tx_sub ON app_financial_transactions(subscription_reference);
CREATE INDEX IF NOT EXISTS idx_app_fin_tx_created ON app_financial_transactions(created_at);

-- 2. Idempotency Key Records
CREATE TABLE IF NOT EXISTS app_financial_idempotency_keys (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    scope VARCHAR(64) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_FLIGHT',
    response_payload_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_fin_idem_key_scope UNIQUE (idempotency_key, scope)
);

CREATE INDEX IF NOT EXISTS idx_app_fin_idem_lookup ON app_financial_idempotency_keys(idempotency_key, scope);

-- 3. Webhook Events
CREATE TABLE IF NOT EXISTS app_financial_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    provider VARCHAR(64) NOT NULL DEFAULT 'RAZORPAY',
    provider_event_id VARCHAR(128) UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    signature VARCHAR(256),
    signature_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED',
    payload_json TEXT NOT NULL,
    processing_status VARCHAR(32) NOT NULL DEFAULT 'PROCESSED',
    error_message TEXT,
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_app_fin_wh_event_id ON app_financial_webhook_events(provider_event_id);

-- 4. Refund Operations
CREATE TABLE IF NOT EXISTS app_financial_refund_operations (
    id BIGSERIAL PRIMARY KEY,
    refund_reference VARCHAR(64) UNIQUE NOT NULL,
    transaction_reference VARCHAR(64) NOT NULL,
    requested_amount NUMERIC(14, 4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    reason TEXT NOT NULL,
    provider_refund_id VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    requested_by VARCHAR(128) NOT NULL,
    approved_by VARCHAR(128),
    approved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    CONSTRAINT fk_app_fin_refund_tx FOREIGN KEY (transaction_reference) REFERENCES app_financial_transactions(transaction_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_fin_ref_tx ON app_financial_refund_operations(transaction_reference);

-- 5. Financial Adjustments
CREATE TABLE IF NOT EXISTS app_financial_adjustments (
    id BIGSERIAL PRIMARY KEY,
    adjustment_reference VARCHAR(64) UNIQUE NOT NULL,
    transaction_reference VARCHAR(64) NOT NULL,
    adjustment_type VARCHAR(32) NOT NULL,
    amount NUMERIC(14, 4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    rationale TEXT NOT NULL,
    performed_by VARCHAR(128) NOT NULL,
    approved_by VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_fin_adj_tx FOREIGN KEY (transaction_reference) REFERENCES app_financial_transactions(transaction_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_fin_adj_tx ON app_financial_adjustments(transaction_reference);

-- 6. Reconciliation Runs
CREATE TABLE IF NOT EXISTS app_financial_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_reference VARCHAR(64) UNIQUE NOT NULL,
    provider VARCHAR(64) NOT NULL DEFAULT 'RAZORPAY',
    period_start TIMESTAMPTZ NOT NULL,
    period_end TIMESTAMPTZ NOT NULL,
    total_scanned INT NOT NULL DEFAULT 0,
    matched_count INT NOT NULL DEFAULT 0,
    discrepancy_count INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    triggered_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_app_fin_rec_run_ref ON app_financial_reconciliation_runs(run_reference);

-- 7. Reconciliation Records
CREATE TABLE IF NOT EXISTS app_financial_reconciliation_records (
    id BIGSERIAL PRIMARY KEY,
    record_id VARCHAR(64) UNIQUE NOT NULL,
    run_reference VARCHAR(64) NOT NULL,
    transaction_reference VARCHAR(64),
    provider_transaction_id VARCHAR(128),
    internal_amount NUMERIC(14, 4),
    provider_amount NUMERIC(14, 4),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    outcome VARCHAR(64) NOT NULL DEFAULT 'MATCHED',
    discrepancy_details TEXT,
    resolution_status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    resolution_notes TEXT,
    resolved_by VARCHAR(128),
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_fin_rec_rec_run FOREIGN KEY (run_reference) REFERENCES app_financial_reconciliation_runs(run_reference) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_fin_rec_rec_run ON app_financial_reconciliation_records(run_reference);
CREATE INDEX IF NOT EXISTS idx_app_fin_rec_outcome ON app_financial_reconciliation_records(outcome);

-- 8. Financial Audit Ledger
CREATE TABLE IF NOT EXISTS app_financial_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    transaction_reference VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    actor VARCHAR(128) NOT NULL,
    actor_role VARCHAR(64),
    sha256_checksum VARCHAR(64) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_fin_audit_tx ON app_financial_audit_ledger(transaction_reference);

-- Baseline Seed Transactions for verification
INSERT INTO app_financial_transactions (
    transaction_reference, business_operation_id, user_id, company_id,
    subscription_reference, provider, provider_order_id, provider_payment_id,
    amount, currency, transaction_type, status, reconciliation_status,
    idempotency_key, refunded_amount, entitlement_applied
) VALUES (
    'FTX-2026-0001',
    'OP-SUB-2026-001',
    1,
    10,
    'SUB-ENT-ENTERPRISE-01',
    'RAZORPAY',
    'order_RpZy8901234',
    'pay_RpZy8901234_capture',
    9999.0000,
    'INR',
    'PAYMENT',
    'CAPTURED',
    'MATCHED',
    'idem_sub_2026_001',
    0.0000,
    TRUE
) ON CONFLICT (transaction_reference) DO NOTHING;

INSERT INTO app_financial_audit_ledger (
    event_id, transaction_reference, action, previous_state, new_state,
    actor, actor_role, sha256_checksum, metadata_json
) VALUES (
    'AUD-FTX-0001',
    'FTX-2026-0001',
    'PAYMENT_CAPTURED',
    'PENDING',
    'CAPTURED',
    'SYSTEM_WEBHOOK_HANDLER',
    'SYSTEM',
    'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    '{"providerPaymentId":"pay_RpZy8901234_capture","amount":9999.00}'
) ON CONFLICT (event_id) DO NOTHING;

