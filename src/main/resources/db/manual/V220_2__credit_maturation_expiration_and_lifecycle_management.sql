-- =============================================================================
-- HIRRAPP MODULE 63: Pending Credits, Maturation, Expiration & Availability
--                    Management
-- Version: V220_2
-- Module: 63 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Non-destructive additive lifecycle, sweep, and ledger correlation
--      columns on referral_credit_award_records:
--        - maturation_processed_at TIMESTAMP WITHOUT TIME ZONE
--        - expiration_processed_at TIMESTAMP WITHOUT TIME ZONE
--        - maturation_tx_reference VARCHAR(64)
--        - expiration_tx_reference VARCHAR(64)
--        - lifecycle_failure_reason TEXT
--        - lifecycle_attempt_count INT NOT NULL DEFAULT 0
--   2. High-performance partial and composite indexes for bounded batch
--      maturation sweeps, expiration sweeps, and tenant lifecycle queries.
--   3. Schema migration registry entry for Module 63 (V220_2).
-- =============================================================================

-- 1. ADDITIVE LIFECYCLE AUDIT AND RECOVERY COLUMNS
ALTER TABLE referral_credit_award_records
    ADD COLUMN IF NOT EXISTS maturation_processed_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS expiration_processed_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS maturation_tx_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS expiration_tx_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS lifecycle_failure_reason TEXT,
    ADD COLUMN IF NOT EXISTS lifecycle_attempt_count INT NOT NULL DEFAULT 0;

-- Backfill legacy records if necessary
UPDATE referral_credit_award_records
SET lifecycle_attempt_count = 0
WHERE lifecycle_attempt_count IS NULL;

-- 2. PARTIAL AND COMPOSITE INDEXES FOR BATCH SWEEPS AND AUDIT QUERIES
CREATE INDEX IF NOT EXISTS idx_ref_cred_award_maturation_sweep
    ON referral_credit_award_records(lifecycle_state, retention_ends_at)
    WHERE lifecycle_state = 'PENDING';

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_expiration_sweep
    ON referral_credit_award_records(lifecycle_state, expiration_at)
    WHERE lifecycle_state = 'AVAILABLE';

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_user_maturation
    ON referral_credit_award_records(referrer_user_id, lifecycle_state, retention_ends_at);

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_comp_maturation
    ON referral_credit_award_records(company_id, lifecycle_state, retention_ends_at);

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
    59,
    'V220_2',
    63,
    'Pending Credits Maturation Expiration and Availability Management',
    'V220_2__credit_maturation_expiration_and_lifecycle_management.sql',
    'SHA256:V220_2_CREDIT_MATURATION_EXPIRATION_AVAILABILITY_MODULE_63',
    CURRENT_USER,
    18,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

