-- =============================================================================
-- HIRRAPP MODULE 65: Configurable Credit Valuation, Pricing Rules & Redemption Policies
-- Version: V220_4
-- Module: 65 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_valuation_policies for versioned platform credit
--      valuation rules (non-monetary internal credit denomination & bounds).
--   2. Non-destructive extension of hirr_credit_redemption_pricing_policies
--      for company-specific overrides, precedence, quantity bounds,
--      promotional discounts, platform-wide restrictions, and rollback lineage.
--   3. Table hirr_credit_pricing_decisions for immutable, auditable pricing
--      quotes/decisions bound to Module 64 credit reservations.
--   4. Non-destructive linkage columns on hirr_credit_reservations.
--   5. Schema migration registry entry for Module 65 (V220_4).
-- =============================================================================

-- 1. HIRR CREDIT VALUATION POLICIES
CREATE TABLE IF NOT EXISTS hirr_credit_valuation_policies (
    id BIGSERIAL PRIMARY KEY,
    valuation_reference VARCHAR(64) NOT NULL,
    valuation_code VARCHAR(64) NOT NULL,
    valuation_version INTEGER NOT NULL DEFAULT 1,
    valuation_name VARCHAR(255) NOT NULL,
    credit_denomination VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
    decimal_scale INTEGER NOT NULL DEFAULT 2,
    monetary_equivalence_forbidden BOOLEAN NOT NULL DEFAULT TRUE,
    cash_withdrawal_forbidden BOOLEAN NOT NULL DEFAULT TRUE,
    default_reservation_ttl_minutes INTEGER NOT NULL DEFAULT 30,
    honor_reserved_quote_on_price_change BOOLEAN NOT NULL DEFAULT TRUE,
    allow_company_pricing_overrides BOOLEAN NOT NULL DEFAULT TRUE,
    max_single_redemption_credits NUMERIC(16, 2) NOT NULL DEFAULT 100000.00,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    description TEXT,
    idempotency_key VARCHAR(128) NOT NULL,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    published_by_user_id BIGINT,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hirr_cred_val_pol_ref UNIQUE (valuation_reference),
    CONSTRAINT uk_hirr_cred_val_pol_idem UNIQUE (idempotency_key),
    CONSTRAINT uk_hirr_cred_val_pol_ver UNIQUE (valuation_code, valuation_version),
    CONSTRAINT chk_hirr_cred_val_pol_scale CHECK (decimal_scale >= 0 AND decimal_scale <= 2),
    CONSTRAINT chk_hirr_cred_val_pol_non_monetary CHECK (monetary_equivalence_forbidden = TRUE AND cash_withdrawal_forbidden = TRUE),
    CONSTRAINT chk_hirr_cred_val_pol_max_red CHECK (max_single_redemption_credits > 0),
    CONSTRAINT chk_hirr_cred_val_pol_ttl CHECK (default_reservation_ttl_minutes > 0 AND default_reservation_ttl_minutes <= 1440)
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_val_pol_code_status
    ON hirr_credit_valuation_policies(valuation_code, status, valuation_version)
    WHERE status = 'ACTIVE';

-- 2. EXTEND HIRR CREDIT REDEMPTION PRICING POLICIES FOR MODULE 65
ALTER TABLE hirr_credit_redemption_pricing_policies
    ADD COLUMN IF NOT EXISTS company_id BIGINT,
    ADD COLUMN IF NOT EXISTS valuation_policy_code VARCHAR(64) DEFAULT 'INTERNAL_PLATFORM_CREDIT_STANDARD',
    ADD COLUMN IF NOT EXISTS priority_precedence INTEGER NOT NULL DEFAULT 100,
    ADD COLUMN IF NOT EXISTS min_quantity INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS max_quantity INTEGER NOT NULL DEFAULT 100,
    ADD COLUMN IF NOT EXISTS promotional_discount_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS promotional_discount_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS allow_zero_credit_promotional BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS platform_wide_restriction BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS redemption_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS allow_company_override BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS rollback_from_version INTEGER,
    ADD COLUMN IF NOT EXISTS superseded_by_version INTEGER,
    ADD COLUMN IF NOT EXISTS published_by_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS published_at TIMESTAMP WITHOUT TIME ZONE;

ALTER TABLE hirr_credit_redemption_pricing_policies
    DROP CONSTRAINT IF EXISTS chk_hirr_cred_price_pol_credits;

ALTER TABLE hirr_credit_redemption_pricing_policies
    ADD CONSTRAINT chk_hirr_cred_price_pol_credits CHECK (
        credits_required > 0 OR (credits_required = 0 AND allow_zero_credit_promotional = TRUE)
    );

ALTER TABLE hirr_credit_redemption_pricing_policies
    DROP CONSTRAINT IF EXISTS chk_hirr_cred_price_pol_qty_bounds;

ALTER TABLE hirr_credit_redemption_pricing_policies
    ADD CONSTRAINT chk_hirr_cred_price_pol_qty_bounds CHECK (
        min_quantity > 0 AND max_quantity >= min_quantity
    );

ALTER TABLE hirr_credit_redemption_pricing_policies
    DROP CONSTRAINT IF EXISTS chk_hirr_cred_price_pol_promo_pct;

ALTER TABLE hirr_credit_redemption_pricing_policies
    ADD CONSTRAINT chk_hirr_cred_price_pol_promo_pct CHECK (
        promotional_discount_percentage >= 0.00 AND promotional_discount_percentage <= 100.00
        AND promotional_discount_credits >= 0.00
    );

CREATE INDEX IF NOT EXISTS idx_hirr_cred_price_comp_feat_status
    ON hirr_credit_redemption_pricing_policies(company_id, feature_type, feature_code, status);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_price_eff_window
    ON hirr_credit_redemption_pricing_policies(status, effective_from, effective_to);

-- 3. HIRR CREDIT PRICING DECISIONS (IMMUTABLE AUDITABLE QUOTES & DECISION SNAPSHOTS)
CREATE TABLE IF NOT EXISTS hirr_credit_pricing_decisions (
    id BIGSERIAL PRIMARY KEY,
    decision_reference VARCHAR(64) NOT NULL,
    policy_id BIGINT,
    policy_reference VARCHAR(64),
    policy_code VARCHAR(64),
    policy_version INTEGER,
    valuation_policy_code VARCHAR(64),
    valuation_policy_version INTEGER,
    scope_resolved VARCHAR(32) NOT NULL,
    company_id BIGINT,
    owner_user_id BIGINT,
    account_type VARCHAR(48) NOT NULL,
    feature_type VARCHAR(64) NOT NULL,
    feature_code VARCHAR(64) NOT NULL,
    applicable_plan_code VARCHAR(64),
    quantity INTEGER NOT NULL DEFAULT 1,
    unit_credit_price NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    gross_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    discount_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    total_credit_requirement NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    entitlement_quantity_granted INTEGER NOT NULL DEFAULT 0,
    entitlement_duration_days INTEGER,
    eligible BOOLEAN NOT NULL DEFAULT FALSE,
    eligibility_decision_code VARCHAR(64) NOT NULL,
    rejection_reasons_json TEXT,
    quote_status VARCHAR(32) NOT NULL DEFAULT 'QUOTED',
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    bound_reservation_reference VARCHAR(64),
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128),
    evaluated_by_user_id BIGINT,
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hirr_cred_price_dec_ref UNIQUE (decision_reference),
    CONSTRAINT uk_hirr_cred_price_dec_idem UNIQUE (idempotency_key),
    CONSTRAINT chk_hirr_cred_price_dec_qty CHECK (quantity > 0),
    CONSTRAINT chk_hirr_cred_price_dec_amounts CHECK (
        unit_credit_price >= 0.00
        AND gross_credit_amount >= 0.00
        AND discount_credit_amount >= 0.00
        AND total_credit_requirement >= 0.00
    )
);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_price_dec_pol
    ON hirr_credit_pricing_decisions(policy_code, policy_version);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_price_dec_owner
    ON hirr_credit_pricing_decisions(account_type, owner_user_id, company_id, evaluated_at DESC);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_price_dec_res
    ON hirr_credit_pricing_decisions(bound_reservation_reference)
    WHERE bound_reservation_reference IS NOT NULL;

-- 4. LINK PRICING DECISIONS TO MODULE 64 CREDIT RESERVATIONS
ALTER TABLE hirr_credit_reservations
    ADD COLUMN IF NOT EXISTS pricing_decision_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS pricing_policy_code VARCHAR(64),
    ADD COLUMN IF NOT EXISTS pricing_policy_version INTEGER;

CREATE INDEX IF NOT EXISTS idx_hirr_cred_res_price_dec
    ON hirr_credit_reservations(pricing_decision_reference)
    WHERE pricing_decision_reference IS NOT NULL;

-- 5. REGISTER MIGRATION IN REFERRAL_SCHEMA_MIGRATIONS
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
    61,
    'V220_4',
    65,
    'Configurable Credit Valuation Pricing Rules and Redemption Policies',
    'V220_4__configurable_credit_valuation_pricing_rules_and_redemption_policies.sql',
    'SHA256:V220_4_CONFIGURABLE_CREDIT_VALUATION_PRICING_POLICIES_MODULE_65',
    CURRENT_USER,
    25,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;
