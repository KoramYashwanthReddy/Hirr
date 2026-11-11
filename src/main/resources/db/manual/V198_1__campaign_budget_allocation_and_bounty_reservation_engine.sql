-- ============================================================================
-- HIRRAPP REFERRAL ENGINE MIGRATION
-- Module 38: Campaign Budget Allocation & Bounty Reservation Engine
-- Version: V198_1
-- Phase 5: Enterprise Bounty Economics & Campaign Budgets
-- ============================================================================

-- 1. Campaign Referral Budgets (Authoritative Campaign-Level Commitment Layer)
CREATE TABLE IF NOT EXISTS campaign_referral_budgets (
    id BIGSERIAL PRIMARY KEY,
    budget_code VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    allocated_budget NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    reserved_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    consumed_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    available_budget NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    is_exhausted BOOLEAN NOT NULL DEFAULT FALSE,
    exhausted_at TIMESTAMP,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uk_crb_code UNIQUE (budget_code),
    CONSTRAINT uk_crb_company_campaign UNIQUE (company_id, campaign_id),
    CONSTRAINT chk_crb_math CHECK (available_budget = (allocated_budget - reserved_amount - consumed_amount)),
    CONSTRAINT chk_crb_balances CHECK (
        allocated_budget >= 0 AND 
        reserved_amount >= 0 AND 
        consumed_amount >= 0 AND 
        available_budget >= 0
    )
);

CREATE INDEX IF NOT EXISTS idx_crb_company ON campaign_referral_budgets(company_id);
CREATE INDEX IF NOT EXISTS idx_crb_campaign ON campaign_referral_budgets(campaign_id);
CREATE INDEX IF NOT EXISTS idx_crb_status ON campaign_referral_budgets(company_id, status);

-- 2. Campaign Budget Allocations (History of Company-to-Campaign Commitments)
CREATE TABLE IF NOT EXISTS campaign_budget_allocations (
    id BIGSERIAL PRIMARY KEY,
    allocation_reference VARCHAR(64) NOT NULL,
    budget_id BIGINT NOT NULL REFERENCES campaign_referral_budgets(id) ON DELETE RESTRICT,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    allocation_type VARCHAR(32) NOT NULL,
    amount NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    previous_allocated_budget NUMERIC(14, 2) NOT NULL,
    new_allocated_budget NUMERIC(14, 2) NOT NULL,
    idempotency_key VARCHAR(128),
    notes TEXT,
    allocated_by_user_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_cba_reference UNIQUE (allocation_reference),
    CONSTRAINT uk_cba_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_cba_amount CHECK (amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_cba_budget ON campaign_budget_allocations(budget_id, created_at);
CREATE INDEX IF NOT EXISTS idx_cba_company_campaign ON campaign_budget_allocations(company_id, campaign_id);

-- 3. Campaign Bounty Reservations (Reward Obligations Reserved Against Budget)
CREATE TABLE IF NOT EXISTS campaign_bounty_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_reference VARCHAR(64) NOT NULL,
    budget_id BIGINT NOT NULL REFERENCES campaign_referral_budgets(id) ON DELETE RESTRICT,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    referral_id BIGINT,
    application_id BIGINT,
    reward_obligation_reference VARCHAR(128) NOT NULL,
    reserved_amount NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'RESERVED',
    idempotency_key VARCHAR(128),
    hold_expires_at TIMESTAMP,
    released_at TIMESTAMP,
    release_reason TEXT,
    consumed_at TIMESTAMP,
    cancelled_at TIMESTAMP,
    cancellation_reason TEXT,
    created_by_user_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uk_cbr_reference UNIQUE (reservation_reference),
    CONSTRAINT uk_cbr_idempotency UNIQUE (idempotency_key),
    CONSTRAINT uk_cbr_company_obligation UNIQUE (company_id, reward_obligation_reference),
    CONSTRAINT chk_cbr_amount CHECK (reserved_amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_cbr_budget_status ON campaign_bounty_reservations(budget_id, status);
CREATE INDEX IF NOT EXISTS idx_cbr_company_campaign ON campaign_bounty_reservations(company_id, campaign_id);
CREATE INDEX IF NOT EXISTS idx_cbr_referral ON campaign_bounty_reservations(referral_id);
CREATE INDEX IF NOT EXISTS idx_cbr_obligation ON campaign_bounty_reservations(reward_obligation_reference);

-- 4. Campaign Budget Audit Logs (Immutable Traceability of Balances & State)
CREATE TABLE IF NOT EXISTS campaign_budget_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    audit_uuid VARCHAR(64) NOT NULL,
    budget_id BIGINT NOT NULL REFERENCES campaign_referral_budgets(id) ON DELETE RESTRICT,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    reservation_id BIGINT REFERENCES campaign_bounty_reservations(id) ON DELETE SET NULL,
    action_type VARCHAR(64) NOT NULL,
    previous_allocated NUMERIC(14, 2) NOT NULL,
    new_allocated NUMERIC(14, 2) NOT NULL,
    previous_reserved NUMERIC(14, 2) NOT NULL,
    new_reserved NUMERIC(14, 2) NOT NULL,
    previous_consumed NUMERIC(14, 2) NOT NULL,
    new_consumed NUMERIC(14, 2) NOT NULL,
    previous_available NUMERIC(14, 2) NOT NULL,
    new_available NUMERIC(14, 2) NOT NULL,
    delta_amount NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    actor_id BIGINT,
    reason TEXT,
    metadata JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_cbal_uuid UNIQUE (audit_uuid)
);

CREATE INDEX IF NOT EXISTS idx_cbal_budget ON campaign_budget_audit_logs(budget_id, created_at);
CREATE INDEX IF NOT EXISTS idx_cbal_company ON campaign_budget_audit_logs(company_id, created_at);

-- 5. Record Catalog Migration
INSERT INTO referral_schema_migrations (
    version,
    description,
    type,
    script,
    installed_by,
    installed_on,
    execution_time_ms,
    success,
    version_rank,
    module_number,
    module_name
) VALUES (
    'V198_1',
    'campaign_budget_allocation_and_bounty_reservation_engine',
    'MANUAL_SQL',
    'V198_1__campaign_budget_allocation_and_bounty_reservation_engine.sql',
    'system',
    CURRENT_TIMESTAMP,
    1,
    TRUE,
    36,
    38,
    'Campaign Budget Allocation & Bounty Reservation Engine'
) ON CONFLICT (version) DO NOTHING;

