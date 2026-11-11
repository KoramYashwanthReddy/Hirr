-- =============================================================================
-- HIRRAPP MODULE 67: Add-On Plan Redemption & Feature Entitlement Integration
-- Version: V220_6
-- Module: 67 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_addon_redemptions to track the end-to-end lifecycle of
--      add-on redemptions paid with Hirr Credits.
--   2. Non-destructive metadata & traceability columns on billing_addon_products
--      and billing_addon_purchases.
--   3. Uniqueness, idempotency, and recovery indexes.
--   4. Schema migration registry entry for Module 67 (V220_6).
-- =============================================================================

-- 1. HIRR CREDIT ADD-ON REDEMPTIONS
CREATE TABLE IF NOT EXISTS hirr_credit_addon_redemptions (
    id BIGSERIAL PRIMARY KEY,
    redemption_reference VARCHAR(64) NOT NULL,
    account_position_id BIGINT NOT NULL,
    wallet_reference VARCHAR(64) NOT NULL,
    account_type VARCHAR(48) NOT NULL,
    owner_user_id BIGINT,
    company_id BIGINT,
    billing_account_id BIGINT,
    related_subscription_id BIGINT,
    addon_id BIGINT NOT NULL,
    addon_code VARCHAR(100) NOT NULL,
    addon_name VARCHAR(150) NOT NULL,
    addon_audience VARCHAR(30) NOT NULL,
    feature_code VARCHAR(100) NOT NULL,
    requested_quantity INTEGER NOT NULL DEFAULT 1,
    granted_units INTEGER NOT NULL DEFAULT 1,
    pricing_decision_reference VARCHAR(64) NOT NULL,
    pricing_policy_code VARCHAR(64) NOT NULL,
    pricing_policy_version INTEGER NOT NULL,
    unit_credit_price NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    discount_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    credits_required NUMERIC(16, 2) NOT NULL,
    reservation_reference VARCHAR(64),
    consumption_tx_reference VARCHAR(64),
    compensation_tx_reference VARCHAR(64),
    addon_purchase_id BIGINT,
    activated_entitlement_id BIGINT,
    entitlement_source VARCHAR(50),
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    redemption_status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    failure_code VARCHAR(64),
    failure_reason TEXT,
    retry_count INTEGER NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint VARCHAR(255) NOT NULL,
    correlation_id VARCHAR(128),
    requested_by_user_id BIGINT,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hirr_cred_addon_red_ref UNIQUE (redemption_reference),
    CONSTRAINT uk_hirr_cred_addon_red_idem UNIQUE (idempotency_key),
    CONSTRAINT fk_hirr_cred_addon_red_acct FOREIGN KEY (account_position_id) REFERENCES hirr_credit_account_positions(id) ON DELETE RESTRICT,
    CONSTRAINT fk_hirr_cred_addon_red_addon FOREIGN KEY (addon_id) REFERENCES billing_addon_products(id) ON DELETE RESTRICT,
    CONSTRAINT chk_hirr_cred_addon_red_credits CHECK (credits_required >= 0.00),
    CONSTRAINT chk_hirr_cred_addon_red_qty CHECK (requested_quantity >= 1),
    CONSTRAINT chk_hirr_cred_addon_red_units CHECK (granted_units >= 0),
    CONSTRAINT chk_hirr_cred_addon_red_retry CHECK (retry_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_addon_red_acct_status
    ON hirr_credit_addon_redemptions(account_position_id, redemption_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_addon_red_user_status
    ON hirr_credit_addon_redemptions(owner_user_id, redemption_status, created_at DESC)
    WHERE owner_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_addon_red_comp_status
    ON hirr_credit_addon_redemptions(company_id, redemption_status, created_at DESC)
    WHERE company_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_addon_red_res_ref
    ON hirr_credit_addon_redemptions(reservation_reference)
    WHERE reservation_reference IS NOT NULL;

-- 2. NON-DESTRUCTIVE ADD-ON CATALOG & PURCHASE EXTENSIONS
ALTER TABLE billing_addon_products
    ADD COLUMN IF NOT EXISTS feature_code VARCHAR(100),
    ADD COLUMN IF NOT EXISTS entitlement_value_type VARCHAR(30) DEFAULT 'NUMERIC',
    ADD COLUMN IF NOT EXISTS requires_active_subscription BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS allow_stacking BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS max_quantity_per_redemption INTEGER NOT NULL DEFAULT 10,
    ADD COLUMN IF NOT EXISTS default_duration_days INTEGER;

ALTER TABLE billing_addon_purchases
    ADD COLUMN IF NOT EXISTS billing_account_id BIGINT,
    ADD COLUMN IF NOT EXISTS subscription_id BIGINT,
    ADD COLUMN IF NOT EXISTS purchased_quantity INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS redemption_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS provisioned_entitlement_id BIGINT,
    ADD COLUMN IF NOT EXISTS purchase_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE';

CREATE UNIQUE INDEX IF NOT EXISTS uk_billing_addon_purch_red_ref
    ON billing_addon_purchases(redemption_reference)
    WHERE redemption_reference IS NOT NULL;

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
    63,
    'V220_6',
    67,
    'Add-On Plan Redemption and Feature Entitlement Integration',
    'V220_6__addon_plan_redemption_and_feature_entitlement_integration.sql',
    'SHA256:V220_6_ADDON_PLAN_REDEMPTION_FEATURE_ENTITLEMENT_MODULE_67',
    CURRENT_USER,
    22,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

