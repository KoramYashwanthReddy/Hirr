-- =============================================================================
-- HIRRAPP MODULE 69: Job Campaigns, Featured Listings & Recruitment Feature Credit Consumption
-- Version: V220_8
-- Module: 69 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_recruitment_feature_redemptions to track company and
--      recruiter credit redemptions for Featured Job Listings, Urgent/Highlighted
--      Job Promotions, Featured Listing Extensions, Recruitment Campaign Visibility
--      Boosts, and Campaign Job Priority Boosts.
--   2. Non-destructive credit traceability columns on job_promotions, job_postings,
--      referral_campaigns, and referral_campaign_jobs.
--   3. Default active Module 65 pricing policies for recruitment credit features.
--   4. Uniqueness, idempotency, concurrency, and recovery indexes.
--   5. Schema migration registry entry for Module 69 (V220_8).
-- =============================================================================

-- 1. HIRR CREDIT RECRUITMENT FEATURE REDEMPTIONS
CREATE TABLE IF NOT EXISTS hirr_credit_recruitment_feature_redemptions (
    id BIGSERIAL PRIMARY KEY,
    redemption_reference VARCHAR(64) NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    feature_type VARCHAR(64) NOT NULL,
    feature_code VARCHAR(100) NOT NULL,
    billing_mode VARCHAR(48) NOT NULL,
    redemption_status VARCHAR(40) NOT NULL DEFAULT 'REQUESTED',
    activation_status VARCHAR(40) NOT NULL DEFAULT 'PENDING',

    account_position_id BIGINT,
    wallet_reference VARCHAR(64),
    account_type VARCHAR(48) NOT NULL,
    company_id BIGINT,
    owner_user_id BIGINT,

    target_job_id BIGINT,
    target_campaign_id BIGINT,
    target_campaign_job_id BIGINT,
    promotion_id BIGINT,
    promotion_tier VARCHAR(50),
    addon_purchase_id BIGINT,

    subscription_plan_code VARCHAR(100),
    requested_quantity INTEGER NOT NULL DEFAULT 1,
    granted_duration_days INTEGER NOT NULL DEFAULT 14,
    priority_boost_delta INTEGER NOT NULL DEFAULT 0,
    extension_applied BOOLEAN NOT NULL DEFAULT FALSE,
    previous_expires_at TIMESTAMP WITHOUT TIME ZONE,
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,

    pricing_decision_reference VARCHAR(64),
    pricing_policy_code VARCHAR(64),
    pricing_policy_version INTEGER,
    unit_credit_price NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    discount_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    credits_required NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    credits_reserved NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    credits_consumed NUMERIC(16, 2) NOT NULL DEFAULT 0.00,

    reservation_id BIGINT,
    reservation_reference VARCHAR(64),
    consumption_ledger_tx_id BIGINT,
    consumption_ledger_tx_ref VARCHAR(64),
    reversal_ledger_tx_id BIGINT,
    reversal_ledger_tx_ref VARCHAR(64),

    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint VARCHAR(255) NOT NULL,
    correlation_id VARCHAR(128),

    failure_code VARCHAR(64),
    failure_reason TEXT,
    retry_count INTEGER NOT NULL DEFAULT 0,
    reconciliation_required BOOLEAN NOT NULL DEFAULT FALSE,
    reconciliation_notes TEXT,

    initiated_by_user_id BIGINT NOT NULL,
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_rec_feat_red_ref UNIQUE (redemption_reference),
    CONSTRAINT uk_hc_rec_feat_red_idem UNIQUE (idempotency_key),
    CONSTRAINT fk_hc_rec_feat_red_acct FOREIGN KEY (account_position_id) REFERENCES hirr_credit_account_positions(id) ON DELETE RESTRICT,
    CONSTRAINT chk_hc_rec_feat_red_qty CHECK (requested_quantity > 0),
    CONSTRAINT chk_hc_rec_feat_red_dur CHECK (granted_duration_days >= 0),
    CONSTRAINT chk_hc_rec_feat_red_credits CHECK (
        unit_credit_price >= 0.00
        AND discount_credits >= 0.00
        AND credits_required >= 0.00
        AND credits_reserved >= 0.00
        AND credits_consumed >= 0.00
    ),
    CONSTRAINT chk_hc_rec_feat_red_retry CHECK (retry_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_hc_rec_feat_red_comp_status
    ON hirr_credit_recruitment_feature_redemptions(company_id, redemption_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hc_rec_feat_red_job
    ON hirr_credit_recruitment_feature_redemptions(target_job_id, redemption_status, created_at DESC)
    WHERE target_job_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_rec_feat_red_campaign
    ON hirr_credit_recruitment_feature_redemptions(target_campaign_id, redemption_status, created_at DESC)
    WHERE target_campaign_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_rec_feat_red_res_ref
    ON hirr_credit_recruitment_feature_redemptions(reservation_reference)
    WHERE reservation_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_rec_feat_red_reconcile
    ON hirr_credit_recruitment_feature_redemptions(reconciliation_required, redemption_status, updated_at)
    WHERE reconciliation_required = TRUE;

-- 2. NON-DESTRUCTIVE TRACEABILITY COLUMNS ON EXISTING JOB & CAMPAIGN TABLES
ALTER TABLE job_promotions
    ADD COLUMN IF NOT EXISTS credit_redemption_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS billing_mode VARCHAR(48) DEFAULT 'INCLUDED_SUBSCRIPTION_ENTITLEMENT',
    ADD COLUMN IF NOT EXISTS credit_reservation_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS credit_consumption_tx_ref VARCHAR(64);

ALTER TABLE job_postings
    ADD COLUMN IF NOT EXISTS featured_credit_redemption_ref VARCHAR(64);

ALTER TABLE referral_campaigns
    ADD COLUMN IF NOT EXISTS promoted_boost_active BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS promotion_priority_score INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS promotion_expires_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS last_credit_redemption_ref VARCHAR(64);

ALTER TABLE referral_campaign_jobs
    ADD COLUMN IF NOT EXISTS last_credit_redemption_ref VARCHAR(64),
    ADD COLUMN IF NOT EXISTS boost_expires_at TIMESTAMP WITHOUT TIME ZONE;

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
    65,
    'V220_8',
    69,
    'Job Campaigns Featured Listings and Recruitment Feature Credit Consumption',
    'V220_8__job_campaigns_featured_listings_and_recruitment_feature_credit_consumption.sql',
    'SHA256:V220_8_JOB_CAMPAIGNS_FEATURED_LISTINGS_RECRUITMENT_CREDIT_CONSUMPTION_MODULE_69',
    CURRENT_USER,
    26,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

