-- =============================================================================
-- HIRRAPP MODULE 70: Credit Redemption Failure Recovery, Idempotency & Reconciliation
-- Version: V220_9
-- Module: 70 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_redemption_recovery_cases for unified, evidence-driven
--      tracking and bounded retry orchestration of incomplete or ambiguous
--      credit redemption operations across Modules 66–69.
--   2. Table hirr_credit_reconciliation_runs for auditable on-demand and
--      scheduled cross-system reconciliation executions.
--   3. Table hirr_credit_reconciliation_findings with deterministic
--      discrepancy_key uniqueness so repeated reconciliation scans never
--      duplicate findings or corrective ledger actions.
--   4. Indexes for stale-operation detection, retry scheduling, and tenant-scoped
--      operational queries.
--   5. Schema migration registry entry for Module 70 (V220_9).
-- =============================================================================

-- 1. HIRR CREDIT REDEMPTION RECOVERY CASES
CREATE TABLE IF NOT EXISTS hirr_credit_redemption_recovery_cases (
    id BIGSERIAL PRIMARY KEY,
    case_reference VARCHAR(64) NOT NULL,
    workflow_type VARCHAR(48) NOT NULL,
    operation_reference VARCHAR(64) NOT NULL,
    operation_sub_type VARCHAR(64),

    account_position_id BIGINT,
    wallet_reference VARCHAR(64),
    account_type VARCHAR(48) NOT NULL,
    company_id BIGINT,
    owner_user_id BIGINT,

    business_resource_type VARCHAR(64),
    business_resource_id BIGINT,

    expected_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    pricing_decision_reference VARCHAR(64),
    pricing_policy_code VARCHAR(64),
    pricing_policy_version INTEGER,

    reservation_reference VARCHAR(64),
    consumption_tx_reference VARCHAR(64),
    release_tx_reference VARCHAR(64),
    compensation_tx_reference VARCHAR(64),

    recovery_state VARCHAR(48) NOT NULL DEFAULT 'REQUESTED',
    previous_recovery_state VARCHAR(48),
    failure_classification VARCHAR(48),
    last_failure_code VARCHAR(64),
    last_failure_reason TEXT,

    retry_count INTEGER NOT NULL DEFAULT 0,
    max_retries INTEGER NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    last_retry_at TIMESTAMP WITHOUT TIME ZONE,

    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint VARCHAR(255),
    correlation_id VARCHAR(128),

    recovery_action_taken VARCHAR(64),
    recovery_notes TEXT,
    reconciled_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by_user_id BIGINT,

    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_rec_case_ref UNIQUE (case_reference),
    CONSTRAINT uk_hc_rec_case_wf_op UNIQUE (workflow_type, operation_reference),
    CONSTRAINT chk_hc_rec_case_credits CHECK (expected_credits >= 0.00),
    CONSTRAINT chk_hc_rec_case_retries CHECK (retry_count >= 0 AND max_retries >= 0)
);

CREATE INDEX IF NOT EXISTS idx_hc_rec_case_state_retry
    ON hirr_credit_redemption_recovery_cases(recovery_state, next_retry_at, updated_at);

CREATE INDEX IF NOT EXISTS idx_hc_rec_case_comp_state
    ON hirr_credit_redemption_recovery_cases(company_id, recovery_state, created_at DESC)
    WHERE company_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_rec_case_user_state
    ON hirr_credit_redemption_recovery_cases(owner_user_id, recovery_state, created_at DESC)
    WHERE owner_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_rec_case_res_ref
    ON hirr_credit_redemption_recovery_cases(reservation_reference)
    WHERE reservation_reference IS NOT NULL;

-- 2. HIRR CREDIT RECONCILIATION RUNS
CREATE TABLE IF NOT EXISTS hirr_credit_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_reference VARCHAR(64) NOT NULL,
    trigger_mode VARCHAR(32) NOT NULL DEFAULT 'ON_DEMAND',
    scope_type VARCHAR(32) NOT NULL DEFAULT 'PLATFORM_WIDE',
    company_id BIGINT,
    owner_user_id BIGINT,
    account_position_id BIGINT,
    workflow_filter VARCHAR(48),

    auto_repair_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    stale_threshold_minutes INTEGER NOT NULL DEFAULT 15,
    batch_limit INTEGER NOT NULL DEFAULT 200,

    run_status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    wallets_scanned INTEGER NOT NULL DEFAULT 0,
    reservations_scanned INTEGER NOT NULL DEFAULT 0,
    redemptions_scanned INTEGER NOT NULL DEFAULT 0,
    inconsistencies_detected INTEGER NOT NULL DEFAULT 0,
    auto_repaired_count INTEGER NOT NULL DEFAULT 0,
    manual_review_count INTEGER NOT NULL DEFAULT 0,
    failed_repairs_count INTEGER NOT NULL DEFAULT 0,

    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128),
    summary_notes TEXT,
    initiated_by_user_id BIGINT,

    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_recon_run_ref UNIQUE (run_reference),
    CONSTRAINT uk_hc_recon_run_idem UNIQUE (idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_hc_recon_run_status_created
    ON hirr_credit_reconciliation_runs(run_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hc_recon_run_comp_created
    ON hirr_credit_reconciliation_runs(company_id, created_at DESC)
    WHERE company_id IS NOT NULL;

-- 3. HIRR CREDIT RECONCILIATION FINDINGS
CREATE TABLE IF NOT EXISTS hirr_credit_reconciliation_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_reference VARCHAR(64) NOT NULL,
    run_id BIGINT NOT NULL,
    run_reference VARCHAR(64) NOT NULL,
    discrepancy_key VARCHAR(190) NOT NULL,

    category VARCHAR(48) NOT NULL,
    discrepancy_type VARCHAR(64) NOT NULL,
    severity VARCHAR(24) NOT NULL DEFAULT 'HIGH',
    workflow_type VARCHAR(48),

    account_position_id BIGINT,
    wallet_reference VARCHAR(64),
    company_id BIGINT,
    owner_user_id BIGINT,

    operation_reference VARCHAR(64),
    reservation_reference VARCHAR(64),
    ledger_tx_reference VARCHAR(64),
    business_resource_type VARCHAR(64),
    business_resource_id BIGINT,

    expected_credits NUMERIC(16, 2),
    actual_credits NUMERIC(16, 2),
    credit_discrepancy_delta NUMERIC(16, 2),

    resolution_status VARCHAR(48) NOT NULL DEFAULT 'OPEN',
    corrective_action_taken VARCHAR(64),
    corrective_tx_reference VARCHAR(64),
    description TEXT NOT NULL,
    evidence_summary TEXT,

    resolved_by_user_id BIGINT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolution_notes TEXT,

    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_recon_finding_ref UNIQUE (finding_reference),
    CONSTRAINT uk_hc_recon_finding_disc_key UNIQUE (discrepancy_key),
    CONSTRAINT fk_hc_recon_finding_run FOREIGN KEY (run_id) REFERENCES hirr_credit_reconciliation_runs(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_hc_recon_finding_status_sev
    ON hirr_credit_reconciliation_findings(resolution_status, severity, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hc_recon_finding_comp
    ON hirr_credit_reconciliation_findings(company_id, resolution_status, created_at DESC)
    WHERE company_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_recon_finding_acct
    ON hirr_credit_reconciliation_findings(account_position_id, resolution_status)
    WHERE account_position_id IS NOT NULL;

-- 4. REGISTER MIGRATION IN REFERRAL_SCHEMA_MIGRATIONS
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
    66,
    'V220_9',
    70,
    'Credit Redemption Failure Recovery Idempotency and Reconciliation',
    'V220_9__credit_redemption_failure_recovery_idempotency_and_reconciliation.sql',
    'SHA256:V220_9_CREDIT_REDEMPTION_FAILURE_RECOVERY_IDEMPOTENCY_RECONCILIATION_MODULE_70',
    CURRENT_USER,
    29,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

