-- =============================================================================
-- HIRRAPP MODULE 66: Subscription Plan Redemption & Entitlement Activation Integration
-- Version: V220_5
-- Module: 66 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_subscription_redemptions to track the end-to-end
--      lifecycle of subscription plan redemptions paid with Hirr Credits.
--   2. Uniqueness, idempotency, and in-flight concurrency protection indexes.
--   3. Non-destructive credit redemption linkage columns on billing_subscriptions.
--   4. Schema migration registry entry for Module 66 (V220_5).
-- =============================================================================

-- 1. HIRR CREDIT SUBSCRIPTION REDEMPTIONS
CREATE TABLE IF NOT EXISTS hirr_credit_subscription_redemptions (
    id BIGSERIAL PRIMARY KEY,
    redemption_reference VARCHAR(64) NOT NULL,
    account_position_id BIGINT NOT NULL,
    wallet_reference VARCHAR(64) NOT NULL,
    account_type VARCHAR(48) NOT NULL,
    owner_user_id BIGINT,
    company_id BIGINT,
    billing_account_id BIGINT,
    plan_id BIGINT NOT NULL,
    plan_code VARCHAR(100) NOT NULL,
    plan_name VARCHAR(150) NOT NULL,
    plan_version_id BIGINT,
    plan_audience VARCHAR(30) NOT NULL,
    billing_interval VARCHAR(30) NOT NULL,
    operation_type VARCHAR(32) NOT NULL DEFAULT 'NEW_SUBSCRIPTION',
    existing_subscription_id BIGINT,
    activated_subscription_id BIGINT,
    pricing_decision_reference VARCHAR(64) NOT NULL,
    pricing_policy_code VARCHAR(64) NOT NULL,
    pricing_policy_version INTEGER NOT NULL,
    credits_required NUMERIC(16, 2) NOT NULL,
    reservation_reference VARCHAR(64),
    consumption_tx_reference VARCHAR(64),
    compensation_tx_reference VARCHAR(64),
    entitlements_provisioned_count INTEGER NOT NULL DEFAULT 0,
    period_start TIMESTAMP WITHOUT TIME ZONE,
    period_end TIMESTAMP WITHOUT TIME ZONE,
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

    CONSTRAINT uk_hirr_cred_sub_red_ref UNIQUE (redemption_reference),
    CONSTRAINT uk_hirr_cred_sub_red_idem UNIQUE (idempotency_key),
    CONSTRAINT fk_hirr_cred_sub_red_acct FOREIGN KEY (account_position_id) REFERENCES hirr_credit_account_positions(id) ON DELETE RESTRICT,
    CONSTRAINT fk_hirr_cred_sub_red_plan FOREIGN KEY (plan_id) REFERENCES billing_subscription_plans(id) ON DELETE RESTRICT,
    CONSTRAINT chk_hirr_cred_sub_red_credits CHECK (credits_required >= 0.00),
    CONSTRAINT chk_hirr_cred_sub_red_ent_cnt CHECK (entitlements_provisioned_count >= 0),
    CONSTRAINT chk_hirr_cred_sub_red_retry CHECK (retry_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_sub_red_acct_status
    ON hirr_credit_subscription_redemptions(account_position_id, redemption_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_sub_red_user_status
    ON hirr_credit_subscription_redemptions(owner_user_id, redemption_status, created_at DESC)
    WHERE owner_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_sub_red_comp_status
    ON hirr_credit_subscription_redemptions(company_id, redemption_status, created_at DESC)
    WHERE company_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_sub_red_res_ref
    ON hirr_credit_subscription_redemptions(reservation_reference)
    WHERE reservation_reference IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_sub_red_inflight
    ON hirr_credit_subscription_redemptions(account_position_id, plan_id, operation_type)
    WHERE redemption_status IN ('REQUESTED', 'VALIDATING', 'CREDITS_RESERVED', 'ACTIVATION_PENDING');

-- 2. NON-DESTRUCTIVE LINKAGE ON BILLING_SUBSCRIPTIONS
ALTER TABLE billing_subscriptions
    ADD COLUMN IF NOT EXISTS last_credit_redemption_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS redeemed_with_credits BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_billing_sub_cred_red_ref
    ON billing_subscriptions(last_credit_redemption_reference)
    WHERE last_credit_redemption_reference IS NOT NULL;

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
    62,
    'V220_5',
    66,
    'Subscription Plan Redemption and Entitlement Activation Integration',
    'V220_5__subscription_plan_redemption_and_entitlement_activation_integration.sql',
    'SHA256:V220_5_SUBSCRIPTION_PLAN_REDEMPTION_ENTITLEMENT_ACTIVATION_MODULE_66',
    CURRENT_USER,
    24,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

