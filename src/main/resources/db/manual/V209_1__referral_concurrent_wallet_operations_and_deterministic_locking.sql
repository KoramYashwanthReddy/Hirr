-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 49: Concurrent Wallet Operations & Deterministic Locking
-- Script: V209_1__referral_concurrent_wallet_operations_and_deterministic_locking.sql
-- =============================================================================

-- 1. INDEXES SUPPORTING DETERMINISTIC LOCK ACQUISITION & SERIALIZED QUERIES
CREATE INDEX IF NOT EXISTS idx_rfa_comp_curr_lock 
ON company_referral_funding_accounts(company_id, currency);

CREATE INDEX IF NOT EXISTS idx_crb_comp_camp_lock 
ON campaign_referral_budgets(company_id, campaign_id);

CREATE INDEX IF NOT EXISTS idx_cbr_ref_lock 
ON campaign_bounty_reservations(reservation_reference);

CREATE INDEX IF NOT EXISTS idx_cbr_comp_camp_res_lock 
ON campaign_bounty_reservations(company_id, campaign_id, reservation_reference);

CREATE INDEX IF NOT EXISTS idx_cbr_comp_status_hold 
ON campaign_bounty_reservations(company_id, status, hold_expires_at);

CREATE INDEX IF NOT EXISTS idx_rbcr_cons_ref 
ON referral_budget_consumption_records(consumption_reference);

-- 2. REINFORCE RESERVATION ARITHMETIC INVARIANTS
ALTER TABLE campaign_bounty_reservations 
DROP CONSTRAINT IF EXISTS chk_cbr_math;

ALTER TABLE campaign_bounty_reservations 
ADD CONSTRAINT chk_cbr_math 
CHECK (remaining_reserved_amount >= 0 AND consumed_amount >= 0 AND (remaining_reserved_amount + consumed_amount) <= reserved_amount);

-- 3. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    47,
    49,
    'V209_1',
    'Referral Concurrent Wallet Operations and Deterministic Locking',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V209_1_referral_concurrent_wallet_operations_and_deterministic_locking')
) ON CONFLICT (version) DO NOTHING;

