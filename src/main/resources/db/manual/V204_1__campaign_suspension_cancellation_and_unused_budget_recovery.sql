-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 44: Campaign Suspension, Cancellation & Unused Budget Recovery
-- Script: V204_1__campaign_suspension_cancellation_and_unused_budget_recovery.sql
-- =============================================================================

-- 1. EXTEND REFERRAL CAMPAIGNS FOR SUSPENSION CAPABILITIES
ALTER TABLE referral_campaigns
    ADD COLUMN IF NOT EXISTS suspended_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS suspension_reason TEXT;

-- 2. UPDATE CAMPAIGN STATUS DOMAIN CONSTRAINT TO INCLUDE SUSPENDED
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_camp_status_domain') THEN
        ALTER TABLE referral_campaigns DROP CONSTRAINT chk_ref_camp_status_domain;
    END IF;

    ALTER TABLE referral_campaigns
        ADD CONSTRAINT chk_ref_camp_status_domain
        CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'SCHEDULED', 'ACTIVE', 'PAUSED', 'SUSPENDED', 'CLOSED', 'CANCELLED', 'ARCHIVED'));
END $$;

-- 3. EXTEND CAMPAIGN REFERRAL BUDGETS FOR RECOVERY TRACKING
ALTER TABLE campaign_referral_budgets
    ADD COLUMN IF NOT EXISTS recovered_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS last_recovered_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS recovery_status VARCHAR(32) NOT NULL DEFAULT 'NOT_REQUESTED';

-- 4. UPDATE BUDGET STATUS DOMAIN CONSTRAINT TO INCLUDE SUSPENDED & CANCELLED
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_crb_status') THEN
        ALTER TABLE campaign_referral_budgets DROP CONSTRAINT chk_crb_status;
    END IF;

    ALTER TABLE campaign_referral_budgets
        ADD CONSTRAINT chk_crb_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'PAUSED', 'SUSPENDED', 'EXHAUSTED', 'CLOSED', 'CANCELLED'));
END $$;

-- 5. CREATE CAMPAIGN BUDGET RECOVERIES TABLE
CREATE TABLE IF NOT EXISTS campaign_budget_recoveries (
    id BIGSERIAL PRIMARY KEY,
    recovery_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    budget_id BIGINT NOT NULL REFERENCES campaign_referral_budgets(id) ON DELETE RESTRICT,
    currency VARCHAR(10) NOT NULL,
    recovered_amount NUMERIC(16, 2) NOT NULL,
    previous_allocated_budget NUMERIC(16, 2) NOT NULL,
    new_allocated_budget NUMERIC(16, 2) NOT NULL,
    previous_company_available_balance NUMERIC(16, 2),
    new_company_available_balance NUMERIC(16, 2),
    recovery_status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    idempotency_key VARCHAR(128) UNIQUE,
    reason_code VARCHAR(64),
    recovery_reason TEXT,
    recovered_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_cbr_recovery_amount CHECK (recovered_amount > 0),
    CONSTRAINT chk_cbr_recovery_status CHECK (recovery_status IN ('PENDING', 'COMPLETED', 'PARTIALLY_COMPLETED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_cbr_recovery_comp ON campaign_budget_recoveries(company_id);
CREATE INDEX IF NOT EXISTS idx_cbr_recovery_camp ON campaign_budget_recoveries(company_id, campaign_id);
CREATE INDEX IF NOT EXISTS idx_cbr_recovery_status ON campaign_budget_recoveries(company_id, recovery_status);
CREATE INDEX IF NOT EXISTS idx_cbr_recovery_created ON campaign_budget_recoveries(created_at);

-- 6. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    42,
    44,
    'V204_1',
    'Campaign Suspension, Cancellation & Unused Budget Recovery',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V204_1_campaign_suspension_cancellation_and_unused_budget_recovery')
) ON CONFLICT (version) DO NOTHING;

