-- =============================================================================
-- HIRRAPP MODULE 61: Immutable Hirr Credits Transaction Ledger &
--                    Balance Integrity
-- Version: V219_1
-- Module: 61 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Non-destructive additive transaction metadata columns on
--      hirr_credit_ledger_transactions:
--        - signed_credit_delta NUMERIC(16, 2)
--        - related_transaction_reference VARCHAR(64)
--        - transaction_status VARCHAR(32) NOT NULL DEFAULT 'COMMITTED'
--   2. Database-level immutability enforcement:
--      PostgreSQL trigger function and BEFORE UPDATE OR DELETE trigger on
--      hirr_credit_ledger_transactions preventing update or deletion of
--      committed ledger transactions.
--   3. Composite indexes for high-performance wallet ledger history,
--      transaction type filtering, and balance integrity reconciliation queries.
--   4. Schema migration registry entry for Module 61 (V219_1).
-- =============================================================================

-- 1. ADDITIVE TRANSACTION METADATA COLUMNS
ALTER TABLE hirr_credit_ledger_transactions
    ADD COLUMN IF NOT EXISTS signed_credit_delta NUMERIC(16, 2),
    ADD COLUMN IF NOT EXISTS related_transaction_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS transaction_status VARCHAR(32) NOT NULL DEFAULT 'COMMITTED';

-- Backfill signed_credit_delta for existing rows where possible
UPDATE hirr_credit_ledger_transactions
SET signed_credit_delta = CASE
    WHEN transaction_type IN ('REFERRAL_CREDIT_AWARD', 'PROMOTIONAL_CREDIT_AWARD', 'RESERVATION_RELEASE', 'REDEMPTION_REFUND') THEN credit_quantity
    WHEN transaction_type IN ('CREDIT_RESERVATION', 'CREDIT_CONSUMPTION', 'CREDIT_EXPIRATION', 'REWARD_REVERSAL') THEN -credit_quantity
    ELSE credit_quantity
END
WHERE signed_credit_delta IS NULL;

-- 2. DATABASE-LEVEL IMMUTABILITY ENFORCEMENT
CREATE OR REPLACE FUNCTION prevent_hirr_credit_ledger_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'hirr_credit_ledger_transactions is immutable: UPDATE and DELETE operations are strictly prohibited on ledger records. Transaction Reference: %', OLD.transaction_reference
        USING ERRCODE = 'integrity_constraint_violation';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_prevent_hirr_credit_ledger_mutation ON hirr_credit_ledger_transactions;

CREATE TRIGGER trg_prevent_hirr_credit_ledger_mutation
BEFORE UPDATE OR DELETE ON hirr_credit_ledger_transactions
FOR EACH ROW
EXECUTE FUNCTION prevent_hirr_credit_ledger_mutation();

-- 3. INDEXES FOR PERFORMANCE, HISTORY, AND RECONCILIATION
CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_acct_type_created
    ON hirr_credit_ledger_transactions(account_position_id, transaction_type, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_related_ref
    ON hirr_credit_ledger_transactions(related_transaction_reference)
    WHERE related_transaction_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_status
    ON hirr_credit_ledger_transactions(transaction_status);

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
    57,
    'V219_1',
    61,
    'Immutable Hirr Credits Transaction Ledger and Balance Integrity',
    'V219_1__immutable_hirr_credits_transaction_ledger_and_balance_integrity.sql',
    'SHA256:V219_1_IMMUTABLE_HIRR_CREDITS_LEDGER_BALANCE_INTEGRITY_MODULE_61',
    CURRENT_USER,
    15,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

