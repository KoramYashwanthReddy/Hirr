-- ==============================================================================
-- HIRRAPP BILLING DOMAIN MIGRATION: MODULE 14
-- File: V144_1__billing_audit_logs_and_financial_reconciliation_indexes.sql
-- Description: Billing Audit Trails, Audit Integrity Chains, Financial
--              Reconciliation Indexes, and Currency Partitioning.
-- ==============================================================================

-- 1. Create Billing Audit Logs Table
CREATE TABLE IF NOT EXISTS billing_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(100) NOT NULL UNIQUE,
    actor_id BIGINT,
    actor_email VARCHAR(100) NOT NULL,
    actor_role VARCHAR(50),
    actor_type VARCHAR(50) NOT NULL DEFAULT 'USER',
    tenant_id BIGINT,
    billing_account_id BIGINT,
    organization_id BIGINT,
    event_category VARCHAR(50) NOT NULL DEFAULT 'BILLING',
    action VARCHAR(100) NOT NULL,
    outcome VARCHAR(50) NOT NULL DEFAULT 'SUCCESS',
    severity VARCHAR(50) NOT NULL DEFAULT 'INFO',
    target_entity VARCHAR(100),
    target_entity_id VARCHAR(100),
    safe_summary VARCHAR(1000),
    diff_json TEXT,
    metadata_json TEXT,
    reason VARCHAR(500),
    ip_address VARCHAR(100),
    correlation_id VARCHAR(100),
    chain_partition_key VARCHAR(64) DEFAULT 'GLOBAL',
    chain_sequence BIGINT,
    previous_hash VARCHAR(128),
    chain_hash VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_audit_billing_account FOREIGN KEY (billing_account_id)
        REFERENCES billing_accounts(id) ON DELETE SET NULL
);

-- Audit Query & Timeline Acceleration Indexes
CREATE INDEX IF NOT EXISTS idx_billing_audit_created ON billing_audit_logs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_billing_audit_action ON billing_audit_logs (action);
CREATE INDEX IF NOT EXISTS idx_billing_audit_account ON billing_audit_logs (billing_account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_billing_audit_category ON billing_audit_logs (event_category, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_billing_audit_target ON billing_audit_logs (target_entity, target_entity_id);
CREATE INDEX IF NOT EXISTS idx_billing_audit_correlation ON billing_audit_logs (correlation_id);
CREATE INDEX IF NOT EXISTS idx_billing_audit_chain ON billing_audit_logs (chain_partition_key, chain_sequence);
CREATE INDEX IF NOT EXISTS idx_billing_audit_actor ON billing_audit_logs (actor_email, created_at DESC);

-- 2. Create Audit Integrity Runs Table
CREATE TABLE IF NOT EXISTS billing_audit_integrity_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(128) NOT NULL UNIQUE,
    partition_key VARCHAR(64) NOT NULL,
    start_sequence BIGINT NOT NULL,
    end_sequence BIGINT NOT NULL,
    records_checked BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    error_details TEXT,
    tampered_event_id VARCHAR(100),
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_integrity_partition ON billing_audit_integrity_runs (partition_key, started_at DESC);

-- 3. Additional Financial Reconciliation & Currency Indexes
CREATE INDEX IF NOT EXISTS idx_rec_disc_category_status ON billing_reconciliation_discrepancies (category, status);
CREATE INDEX IF NOT EXISTS idx_rec_disc_rule ON billing_reconciliation_discrepancies (detection_rule);
CREATE INDEX IF NOT EXISTS idx_rec_disc_account_created ON billing_reconciliation_discrepancies (billing_account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_run_start_status ON billing_reconciliation_runs (start_time DESC, status);

