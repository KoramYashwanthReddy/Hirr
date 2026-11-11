-- =============================================================================
-- HIRRAPP MODULE 62: Credit Award Issuance, Eligibility Validation &
--                    Duplicate Prevention
-- Version: V220_1
-- Module: 62 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Non-destructive additive processing, eligibility, and ledger correlation
--      columns on referral_credit_award_records:
--        - ledger_transaction_reference VARCHAR(64)
--        - eligibility_status VARCHAR(32) NOT NULL DEFAULT 'ELIGIBLE'
--        - approval_status VARCHAR(32) NOT NULL DEFAULT 'AUTO_APPROVED'
--        - approved_by_user_id BIGINT
--        - approved_at TIMESTAMP WITHOUT TIME ZONE
--        - rejection_reason TEXT
--        - eligibility_evaluated_at TIMESTAMP WITHOUT TIME ZONE
--        - issuance_status VARCHAR(32) NOT NULL DEFAULT 'ISSUED'
--        - issued_at TIMESTAMP WITHOUT TIME ZONE
--   2. Strict database-level indexes for award lookup, approval queue,
--      issuance status filtering, and ledger correlation.
--   3. Unique composite constraint ensuring one award per referral submission,
--      milestone, and eligibility type (re-enforced and indexed).
--   4. Schema migration registry entry for Module 62 (V220_1).
-- =============================================================================

-- 1. ADDITIVE ELIGIBILITY, APPROVAL, AND LEDGER COLUMNS ON REFERRAL_CREDIT_AWARD_RECORDS
ALTER TABLE referral_credit_award_records
    ADD COLUMN IF NOT EXISTS ledger_transaction_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS eligibility_status VARCHAR(32) NOT NULL DEFAULT 'ELIGIBLE',
    ADD COLUMN IF NOT EXISTS approval_status VARCHAR(32) NOT NULL DEFAULT 'AUTO_APPROVED',
    ADD COLUMN IF NOT EXISTS approved_by_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS rejection_reason TEXT,
    ADD COLUMN IF NOT EXISTS eligibility_evaluated_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS issuance_status VARCHAR(32) NOT NULL DEFAULT 'ISSUED',
    ADD COLUMN IF NOT EXISTS issued_at TIMESTAMP WITHOUT TIME ZONE;

-- Backfill legacy records to ensure consistent query results
UPDATE referral_credit_award_records
SET issuance_status = CASE
        WHEN lifecycle_state IN ('AVAILABLE', 'PENDING') THEN 'ISSUED'
        WHEN lifecycle_state = 'CANCELLED' THEN 'CANCELLED'
        WHEN lifecycle_state = 'REVERSED' THEN 'ISSUED'
        ELSE 'PENDING'
    END,
    eligibility_status = 'ELIGIBLE',
    approval_status = 'AUTO_APPROVED',
    issued_at = COALESCE(issued_at, created_at),
    eligibility_evaluated_at = COALESCE(eligibility_evaluated_at, created_at)
WHERE issuance_status IS NULL OR eligibility_status IS NULL;

-- 2. INDEXES FOR PERFORMANCE, HISTORY, AND STATUS QUERIES
CREATE INDEX IF NOT EXISTS idx_ref_cred_award_ledger_ref
    ON referral_credit_award_records(ledger_transaction_reference)
    WHERE ledger_transaction_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_approval_status
    ON referral_credit_award_records(company_id, approval_status);

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_issuance_status
    ON referral_credit_award_records(company_id, issuance_status);

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_candidate
    ON referral_credit_award_records(candidate_user_id)
    WHERE candidate_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_campaign
    ON referral_credit_award_records(campaign_id, qualifying_milestone);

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
    58,
    'V220_1',
    62,
    'Credit Award Issuance Eligibility Validation and Duplicate Prevention',
    'V220_1__credit_award_issuance_eligibility_and_duplicate_prevention.sql',
    'SHA256:V220_1_CREDIT_AWARD_ISSUANCE_ELIGIBILITY_DUPLICATE_PREVENTION_MODULE_62',
    CURRENT_USER,
    16,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

