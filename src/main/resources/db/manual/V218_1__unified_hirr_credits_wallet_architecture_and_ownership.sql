-- =============================================================================
-- HIRRAPP MODULE 60: Unified Hirr Credits Wallet Architecture &
--                    Account Ownership Management
-- Version: V218_1
-- Module: 60 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Non-destructive additive wallet lifecycle, ownership integrity, and
--      provisioning metadata columns on hirr_credit_account_positions.
--   2. Strict database-level ownership integrity CHECK constraint enforcing
--      mutually exclusive ownership rules for INDIVIDUAL_CREDIT_ACCOUNT,
--      COMPANY_CREDIT_ACCOUNT, and PLATFORM_PROMOTIONAL_SOURCE wallets.
--   3. Partial unique index for PLATFORM_PROMOTIONAL_SOURCE wallets by
--      platform_wallet_code to prevent duplicate platform promotional wallets.
--   4. Schema migration registry entry for Module 60 (V218_1).
-- =============================================================================

-- 1. ADDITIVE WALLET LIFECYCLE & OWNERSHIP COLUMNS ON HIRR_CREDIT_ACCOUNT_POSITIONS
ALTER TABLE hirr_credit_account_positions
    ADD COLUMN IF NOT EXISTS wallet_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN IF NOT EXISTS wallet_purpose VARCHAR(64) NOT NULL DEFAULT 'GENERAL_CREDITS',
    ADD COLUMN IF NOT EXISTS platform_wallet_code VARCHAR(64),
    ADD COLUMN IF NOT EXISTS provisioning_source VARCHAR(64) NOT NULL DEFAULT 'ON_DEMAND',
    ADD COLUMN IF NOT EXISTS provisioned_by_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS policy_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS status_reason TEXT,
    ADD COLUMN IF NOT EXISTS status_changed_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS status_changed_by_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE;

-- Normalize any legacy/existing rows before adding strict CHECK constraints
UPDATE hirr_credit_account_positions
SET wallet_status = 'ACTIVE'
WHERE wallet_status IS NULL;

UPDATE hirr_credit_account_positions
SET wallet_purpose = 'GENERAL_CREDITS'
WHERE wallet_purpose IS NULL;

UPDATE hirr_credit_account_positions
SET provisioning_source = 'ON_DEMAND'
WHERE provisioning_source IS NULL;

UPDATE hirr_credit_account_positions
SET platform_wallet_code = 'PLATFORM_PROMO_DEFAULT_' || id
WHERE account_type = 'PLATFORM_PROMOTIONAL_SOURCE'
  AND (platform_wallet_code IS NULL OR BTRIM(platform_wallet_code) = '');

-- 2. DATABASE-LEVEL WALLET STATUS & OWNERSHIP INTEGRITY CONSTRAINTS
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_hirr_cred_acct_pos_wallet_status'
    ) THEN
        ALTER TABLE hirr_credit_account_positions
            ADD CONSTRAINT chk_hirr_cred_acct_pos_wallet_status
            CHECK (wallet_status IN ('ACTIVE', 'SUSPENDED', 'CLOSED'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_hirr_cred_acct_pos_ownership'
    ) THEN
        ALTER TABLE hirr_credit_account_positions
            ADD CONSTRAINT chk_hirr_cred_acct_pos_ownership
            CHECK (
                (account_type = 'INDIVIDUAL_CREDIT_ACCOUNT' AND owner_user_id IS NOT NULL AND company_id IS NULL AND platform_wallet_code IS NULL)
                OR (account_type = 'COMPANY_CREDIT_ACCOUNT' AND company_id IS NOT NULL AND platform_wallet_code IS NULL)
                OR (account_type = 'PLATFORM_PROMOTIONAL_SOURCE' AND owner_user_id IS NULL AND company_id IS NULL AND platform_wallet_code IS NOT NULL)
            );
    END IF;
END $$;

-- 3. INDEXES & UNIQUENESS FOR PLATFORM PROMOTIONAL WALLETS AND STATUS QUERIES
CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_acct_pos_platform
    ON hirr_credit_account_positions(account_type, platform_wallet_code)
    WHERE account_type = 'PLATFORM_PROMOTIONAL_SOURCE' AND platform_wallet_code IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_acct_pos_status
    ON hirr_credit_account_positions(account_type, wallet_status);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_acct_pos_owner_user
    ON hirr_credit_account_positions(owner_user_id)
    WHERE owner_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_acct_pos_company
    ON hirr_credit_account_positions(company_id)
    WHERE company_id IS NOT NULL;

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
    56,
    'V218_1',
    60,
    'Unified Hirr Credits Wallet Architecture & Account Ownership Management',
    'V218_1__unified_hirr_credits_wallet_architecture_and_ownership.sql',
    'SHA256:V218_1_HIRR_CREDITS_WALLET_OWNERSHIP_MODULE_60',
    CURRENT_USER,
    18,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

