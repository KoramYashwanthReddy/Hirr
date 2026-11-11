-- =============================================================================
-- HIRRAPP MODULE 68: Resume Intelligence, Parsing & Profile Enrichment Credit Consumption
-- Version: V220_7
-- Module: 68 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_resume_operations to track logical user-requested
--      resume intelligence, parsing, reprocessing, and profile enrichment
--      operations across included quota, add-on entitlement, and Hirr Credits.
--   2. Non-destructive billing traceability columns on resume_processing_jobs,
--      resume_parsing_usage_operations, and profile_enrichment_operations.
--   3. Uniqueness, idempotency, concurrency, and recovery indexes.
--   4. Schema migration registry entry for Module 68 (V220_7).
-- =============================================================================

-- 1. HIRR CREDIT RESUME OPERATIONS
CREATE TABLE IF NOT EXISTS hirr_credit_resume_operations (
    id BIGSERIAL PRIMARY KEY,
    operation_reference VARCHAR(64) NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    feature_type VARCHAR(64) NOT NULL,
    feature_code VARCHAR(100) NOT NULL,
    billing_mode VARCHAR(40) NOT NULL,
    operation_status VARCHAR(40) NOT NULL DEFAULT 'INITIATED',
    billing_status VARCHAR(40) NOT NULL DEFAULT 'PENDING',

    owner_user_id BIGINT NOT NULL,
    company_id BIGINT,
    account_position_id BIGINT,
    wallet_reference VARCHAR(64),
    account_type VARCHAR(48),

    document_id BIGINT NOT NULL,
    resume_version_id BIGINT,
    staging_id BIGINT,
    target_job_id BIGINT,

    processing_job_id BIGINT,
    processing_job_key VARCHAR(64),
    quota_usage_operation_id BIGINT,
    addon_purchase_id BIGINT,
    enrichment_operation_id BIGINT,
    enrichment_key VARCHAR(64),

    subscription_plan_code VARCHAR(100),
    pricing_decision_reference VARCHAR(64),
    pricing_policy_code VARCHAR(64),
    pricing_policy_version INTEGER,
    credits_required NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    credits_reserved NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    credits_consumed NUMERIC(16, 2) NOT NULL DEFAULT 0.00,

    reservation_id BIGINT,
    reservation_reference VARCHAR(64),
    consumption_ledger_tx_id BIGINT,
    consumption_ledger_tx_ref VARCHAR(64),
    reversal_ledger_tx_id BIGINT,
    reversal_ledger_tx_ref VARCHAR(64),

    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint VARCHAR(255) NOT NULL,
    correlation_id VARCHAR(128),

    failure_code VARCHAR(64),
    failure_reason TEXT,
    retry_count INTEGER NOT NULL DEFAULT 0,
    reconciliation_required BOOLEAN NOT NULL DEFAULT FALSE,
    reconciliation_notes TEXT,

    initiated_by_user_id BIGINT NOT NULL,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    settled_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_resume_op_ref UNIQUE (operation_reference),
    CONSTRAINT uk_hc_resume_op_idem UNIQUE (idempotency_key),
    CONSTRAINT fk_hc_resume_op_acct FOREIGN KEY (account_position_id) REFERENCES hirr_credit_account_positions(id) ON DELETE RESTRICT,
    CONSTRAINT chk_hc_resume_op_credits_req CHECK (credits_required >= 0.00),
    CONSTRAINT chk_hc_resume_op_credits_res CHECK (credits_reserved >= 0.00),
    CONSTRAINT chk_hc_resume_op_credits_con CHECK (credits_consumed >= 0.00),
    CONSTRAINT chk_hc_resume_op_retry CHECK (retry_count >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_hc_resume_op_proc_job_key
    ON hirr_credit_resume_operations(processing_job_key)
    WHERE processing_job_key IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_hc_resume_op_enrichment_id
    ON hirr_credit_resume_operations(enrichment_operation_id)
    WHERE enrichment_operation_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_resume_op_user_status
    ON hirr_credit_resume_operations(owner_user_id, operation_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hc_resume_op_doc_type
    ON hirr_credit_resume_operations(document_id, operation_type, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hc_resume_op_res_ref
    ON hirr_credit_resume_operations(reservation_reference)
    WHERE reservation_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_resume_op_reconcile
    ON hirr_credit_resume_operations(reconciliation_required, billing_status, updated_at)
    WHERE reconciliation_required = TRUE;

-- 2. NON-DESTRUCTIVE TRACEABILITY EXTENSIONS ON EXISTING RESUME TABLES
ALTER TABLE resume_processing_jobs
    ADD COLUMN IF NOT EXISTS credit_operation_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS billing_mode VARCHAR(40) DEFAULT 'INCLUDED_SUBSCRIPTION_QUOTA',
    ADD COLUMN IF NOT EXISTS credit_reservation_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_consumption_tx_ref VARCHAR(64);

ALTER TABLE resume_parsing_usage_operations
    ADD COLUMN IF NOT EXISTS credit_operation_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS billing_mode VARCHAR(40) DEFAULT 'INCLUDED_SUBSCRIPTION_QUOTA';

ALTER TABLE profile_enrichment_operations
    ADD COLUMN IF NOT EXISTS credit_operation_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS billing_mode VARCHAR(40),
    ADD COLUMN IF NOT EXISTS credit_reservation_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_consumption_tx_ref VARCHAR(64);

-- 3. REGISTER MIGRATION IN REFERRAL_SCHEMA_MIGRATIONS
INSERT INTO referral_schema_migrations (
    version_rank,
    version_code,
    module_number,
    description,
    script_name,
    checksum,
    installed_by,
    execution_time_ms,
    success
) VALUES (
    64,
    'V220_7',
    68,
    'Resume Intelligence Parsing and Profile Enrichment Credit Consumption',
    'V220_7__resume_intelligence_parsing_and_profile_enrichment_credit_consumption.sql',
    'SHA256:V220_7_RESUME_INTELLIGENCE_PARSING_ENRICHMENT_CREDIT_CONSUMPTION_MODULE_68',
    CURRENT_USER,
    24,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

