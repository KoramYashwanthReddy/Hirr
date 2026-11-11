-- ============================================================================
-- HIRRAPP REFERRAL ENGINE MIGRATION
-- Module 42: Budget Consumption, Reservation Release & Financial Limit Enforcement
-- Version: V202_1
-- Phase 5: Enterprise Bounty Economics & Campaign Budgets
-- ============================================================================

-- 1. Extend Campaign Bounty Reservations with fine-grained consumption tracking
ALTER TABLE campaign_bounty_reservations 
    ADD COLUMN IF NOT EXISTS consumed_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00;

ALTER TABLE campaign_bounty_reservations 
    ADD COLUMN IF NOT EXISTS remaining_reserved_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00;

ALTER TABLE campaign_bounty_reservations 
    ADD COLUMN IF NOT EXISTS is_partially_consumed BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE campaign_bounty_reservations 
    ADD COLUMN IF NOT EXISTS last_consumption_reference VARCHAR(64);

-- Backfill remaining_reserved_amount for active reservations
UPDATE campaign_bounty_reservations
SET remaining_reserved_amount = reserved_amount
WHERE status = 'RESERVED' AND (remaining_reserved_amount IS NULL OR remaining_reserved_amount = 0.00);

-- Backfill consumed_amount for already consumed reservations
UPDATE campaign_bounty_reservations
SET consumed_amount = reserved_amount, remaining_reserved_amount = 0.00
WHERE status = 'CONSUMED' AND (consumed_amount IS NULL OR consumed_amount = 0.00);

-- 2. Referral Budget Consumption Records (Immutable execution history)
CREATE TABLE IF NOT EXISTS referral_budget_consumption_records (
    id BIGSERIAL PRIMARY KEY,
    consumption_reference VARCHAR(64) NOT NULL,
    reservation_id BIGINT NOT NULL REFERENCES campaign_bounty_reservations(id) ON DELETE RESTRICT,
    budget_id BIGINT NOT NULL REFERENCES campaign_referral_budgets(id) ON DELETE RESTRICT,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    reward_obligation_reference VARCHAR(128) NOT NULL,
    consumed_amount NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    payout_reference VARCHAR(128),
    is_partial BOOLEAN NOT NULL DEFAULT FALSE,
    remaining_reserved_after NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    idempotency_key VARCHAR(128),
    notes TEXT,
    consumed_by_user_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_rbcr_reference UNIQUE (consumption_reference),
    CONSTRAINT uk_rbcr_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_rbcr_amount CHECK (consumed_amount > 0),
    CONSTRAINT chk_rbcr_remaining CHECK (remaining_reserved_after >= 0)
);

CREATE INDEX IF NOT EXISTS idx_rbcr_company_campaign ON referral_budget_consumption_records(company_id, campaign_id);
CREATE INDEX IF NOT EXISTS idx_rbcr_reservation ON referral_budget_consumption_records(reservation_id);
CREATE INDEX IF NOT EXISTS idx_rbcr_obligation ON referral_budget_consumption_records(reward_obligation_reference);
CREATE INDEX IF NOT EXISTS idx_rbcr_created_at ON referral_budget_consumption_records(company_id, created_at);

-- 3. Referral Financial & Spending Limits (Company & Campaign Governance)
CREATE TABLE IF NOT EXISTS referral_financial_limits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT, -- NULL denotes company-wide default limits
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    max_campaign_allocation NUMERIC(14, 2),
    max_individual_reservation NUMERIC(14, 2),
    max_outstanding_reservations_amount NUMERIC(14, 2),
    max_monthly_spend NUMERIC(14, 2),
    current_monthly_spend NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    spend_period_start DATE,
    is_financial_locked BOOLEAN NOT NULL DEFAULT FALSE,
    lock_reason TEXT,
    locked_at TIMESTAMP,
    locked_by_user_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_rfl_amounts CHECK (
        (max_campaign_allocation IS NULL OR max_campaign_allocation >= 0) AND
        (max_individual_reservation IS NULL OR max_individual_reservation >= 0) AND
        (max_outstanding_reservations_amount IS NULL OR max_outstanding_reservations_amount >= 0) AND
        (max_monthly_spend IS NULL OR max_monthly_spend >= 0) AND
        current_monthly_spend >= 0
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_rfl_company_null_campaign 
    ON referral_financial_limits(company_id) 
    WHERE campaign_id IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_rfl_company_campaign 
    ON referral_financial_limits(company_id, campaign_id) 
    WHERE campaign_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_rfl_company ON referral_financial_limits(company_id);
CREATE INDEX IF NOT EXISTS idx_rfl_campaign ON referral_financial_limits(campaign_id);

-- 4. Register Module 42 in Schema Migrations Catalog
INSERT INTO referral_schema_migrations (
    version,
    module_name,
    description,
    author,
    checksum,
    execution_time_ms,
    success,
    version_rank,
    module_number
) VALUES (
    'V202_1',
    'referral_budget_consumption_reservation_release_and_financial_limit_enforcement',
    'Budget Consumption, Reservation Release & Financial Limit Enforcement tables, constraints, and audit structures',
    'HirrApp Financial Architecture Engine',
    'c2021fb7a641d9990e1811a432578bfb0198',
    45,
    TRUE,
    40,
    42
) ON CONFLICT (version) DO UPDATE SET
    success = TRUE,
    updated_at = CURRENT_TIMESTAMP;

