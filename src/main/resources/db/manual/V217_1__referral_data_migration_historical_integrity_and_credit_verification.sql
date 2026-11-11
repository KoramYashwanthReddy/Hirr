-- =============================================================================
-- HIRRAPP MODULE 59: Referral Data Migration, Historical Integrity &
--                    End-to-End Credit Transformation Verification
-- Version: V217_1
-- Module: 59 of 99
-- Description:
--   1. Non-destructive historical classification safeguard: marks pre-conversion
--      monetary eligibility and calculation records (where credit_award_reference
--      IS NULL and credit_reward_quantity = 0.00 and reward_amount > 0.00) as
--      'LEGACY_MONETARY' so historical monetary records are never implicitly
--      reinterpreted as Hirr Credits.
--   2. Creates referral_credit_migration_runs for auditable, idempotent dry-run,
--      controlled execution, and verification runs.
--   3. Creates referral_credit_migration_exceptions for quarantining and
--      tracking ambiguous records, unapproved conversion candidates, duplicate
--      reward candidates, balance mismatches, and reversal anomalies.
-- =============================================================================

-- 1. SAFE HISTORICAL CLASSIFICATION OF PRE-EXISTING MONETARY ELIGIBILITY & CALCULATION RECORDS
UPDATE referral_hiring_reward_eligibilities
SET reward_unit_type = 'LEGACY_MONETARY'
WHERE credit_award_reference IS NULL
  AND credit_reward_quantity = 0.00
  AND reward_amount > 0.00
  AND reward_unit_type = 'HIRR_CREDITS';

UPDATE referral_interview_reward_eligibilities
SET reward_unit_type = 'LEGACY_MONETARY'
WHERE credit_award_reference IS NULL
  AND credit_reward_quantity = 0.00
  AND reward_amount > 0.00
  AND reward_unit_type = 'HIRR_CREDITS';

UPDATE referral_reward_calculations
SET reward_unit_type = 'LEGACY_MONETARY'
WHERE credit_award_reference IS NULL
  AND credit_reward_quantity = 0.00
  AND calculated_reward_amount > 0.00
  AND reward_unit_type = 'HIRR_CREDITS';

-- 2. REFERRAL CREDIT MIGRATION RUNS (AUDITABLE MIGRATION & VERIFICATION EXECUTIONS)
CREATE TABLE IF NOT EXISTS referral_credit_migration_runs (
    id BIGSERIAL PRIMARY KEY,
    run_reference VARCHAR(64) NOT NULL,
    migration_version VARCHAR(32) NOT NULL DEFAULT 'V217_1',
    execution_mode VARCHAR(32) NOT NULL,
    company_id BIGINT,
    status VARCHAR(32) NOT NULL,
    batch_size INTEGER NOT NULL DEFAULT 100,
    records_examined INTEGER NOT NULL DEFAULT 0,
    legacy_monetary_preserved_count INTEGER NOT NULL DEFAULT 0,
    authoritative_credit_verified_count INTEGER NOT NULL DEFAULT 0,
    historical_promise_flagged_count INTEGER NOT NULL DEFAULT 0,
    ambiguous_quarantined_count INTEGER NOT NULL DEFAULT 0,
    duplicate_candidate_count INTEGER NOT NULL DEFAULT 0,
    records_updated_count INTEGER NOT NULL DEFAULT 0,
    exceptions_detected_count INTEGER NOT NULL DEFAULT 0,
    monetary_journals_verified_count INTEGER NOT NULL DEFAULT 0,
    closed_period_snapshots_verified_count INTEGER NOT NULL DEFAULT 0,
    monetary_integrity_verified BOOLEAN NOT NULL DEFAULT FALSE,
    credit_integrity_verified BOOLEAN NOT NULL DEFAULT FALSE,
    attribution_integrity_verified BOOLEAN NOT NULL DEFAULT FALSE,
    idempotency_key VARCHAR(128) NOT NULL,
    initiated_by_user_id BIGINT,
    initiated_by_role VARCHAR(64),
    summary_json TEXT,
    failure_reason TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_cred_mig_run_ref UNIQUE (run_reference),
    CONSTRAINT uk_ref_cred_mig_run_idem UNIQUE (idempotency_key),
    CONSTRAINT chk_ref_cred_mig_mode CHECK (execution_mode IN ('DRY_RUN', 'CONTROLLED_EXECUTION', 'VERIFICATION_ONLY')),
    CONSTRAINT chk_ref_cred_mig_status CHECK (status IN ('RUNNING', 'COMPLETED', 'COMPLETED_WITH_EXCEPTIONS', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_ref_cred_mig_run_comp ON referral_credit_migration_runs(company_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ref_cred_mig_run_status ON referral_credit_migration_runs(status, created_at DESC);

-- 3. REFERRAL CREDIT MIGRATION EXCEPTIONS (QUARANTINED & FLAGGED RECORDS)
CREATE TABLE IF NOT EXISTS referral_credit_migration_exceptions (
    id BIGSERIAL PRIMARY KEY,
    exception_reference VARCHAR(64) NOT NULL,
    migration_run_id BIGINT NOT NULL REFERENCES referral_credit_migration_runs(id) ON DELETE CASCADE,
    company_id BIGINT,
    record_classification VARCHAR(64) NOT NULL,
    exception_category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    source_table VARCHAR(64) NOT NULL,
    source_record_id BIGINT,
    source_reference VARCHAR(128),
    diagnostic_summary TEXT NOT NULL,
    resolution_status VARCHAR(48) NOT NULL DEFAULT 'OPEN',
    resolved_by_user_id BIGINT,
    resolution_notes TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_cred_mig_exc_ref UNIQUE (exception_reference)
);

CREATE INDEX IF NOT EXISTS idx_ref_cred_mig_exc_run ON referral_credit_migration_exceptions(migration_run_id);
CREATE INDEX IF NOT EXISTS idx_ref_cred_mig_exc_comp_status ON referral_credit_migration_exceptions(company_id, resolution_status);
CREATE INDEX IF NOT EXISTS idx_ref_cred_mig_exc_cat ON referral_credit_migration_exceptions(exception_category, resolution_status);

-- 4. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
INSERT INTO referral_schema_migrations (
    version_rank,
    module_number,
    version,
    description,
    applied_by,
    applied_at,
    verified_at,
    verification_hash
) VALUES (
    55,
    59,
    'V217_1',
    'Referral Data Migration, Historical Integrity and End-to-End Credit Transformation Verification',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V217_1_referral_data_migration_historical_integrity_and_credit_verification')
) ON CONFLICT (version) DO NOTHING;

