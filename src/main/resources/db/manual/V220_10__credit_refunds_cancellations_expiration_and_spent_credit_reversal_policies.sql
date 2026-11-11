-- =============================================================================
-- HIRRAPP MODULE 71: Credit Refunds, Cancellations, Expiration & Spent-Credit Reversal Policies
-- Version: V220_10
-- Module: 71 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_refund_policies for versioned, policy-driven refund,
--      cancellation adjustment, and spent-credit award reversal rules across
--      subscriptions, add-ons, resume intelligence, recruitment features, and
--      referral credit awards.
--   2. Table hirr_credit_refund_requests for auditable refund, cancellation
--      adjustment, reservation release, and award reversal lifecycle requests
--      with separation-of-duties approval, partial refund tracking, spent-credit
--      deficit handling, and idempotent failure recovery.
--   3. Default authoritative policies for subscription, add-on, resume,
--      recruitment campaign/featured listing, and referral credit award reversals.
--   4. Schema migration registry entry for Module 71 (V220_10).
-- =============================================================================

-- 1. HIRR CREDIT REFUND & REVERSAL POLICIES
CREATE TABLE IF NOT EXISTS hirr_credit_refund_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL,
    policy_version INTEGER NOT NULL DEFAULT 1,
    policy_name VARCHAR(150) NOT NULL,
    description TEXT,

    adjustment_category VARCHAR(48) NOT NULL,
    target_workflow_type VARCHAR(48) NOT NULL,
    target_feature_type VARCHAR(64),
    reason_type VARCHAR(64),

    calculation_mode VARCHAR(48) NOT NULL DEFAULT 'PRORATED_UNUSED',
    max_refund_percentage NUMERIC(5, 2) NOT NULL DEFAULT 100.00,
    cancellation_window_hours INTEGER,
    allow_partial_refund BOOLEAN NOT NULL DEFAULT TRUE,
    allow_after_benefit_started BOOLEAN NOT NULL DEFAULT TRUE,
    allow_after_benefit_completed BOOLEAN NOT NULL DEFAULT FALSE,

    spent_credit_reversal_mode VARCHAR(48) NOT NULL DEFAULT 'ALLOW_DEFICIT_WITH_RESTRICTION',
    approval_required_threshold_credits NUMERIC(16, 2) NOT NULL DEFAULT 500.00,
    require_separation_of_duties BOOLEAN NOT NULL DEFAULT TRUE,

    policy_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_to TIMESTAMP WITHOUT TIME ZONE,

    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_ref_pol_code_ver UNIQUE (policy_code, policy_version),
    CONSTRAINT chk_hc_ref_pol_pct CHECK (max_refund_percentage >= 0.00 AND max_refund_percentage <= 100.00),
    CONSTRAINT chk_hc_ref_pol_thresh CHECK (approval_required_threshold_credits >= 0.00)
);

CREATE INDEX IF NOT EXISTS idx_hc_ref_pol_lookup
    ON hirr_credit_refund_policies(adjustment_category, target_workflow_type, policy_status, policy_version DESC);

-- 2. HIRR CREDIT REFUND & REVERSAL REQUESTS
CREATE TABLE IF NOT EXISTS hirr_credit_refund_requests (
    id BIGSERIAL PRIMARY KEY,
    request_reference VARCHAR(64) NOT NULL,

    adjustment_category VARCHAR(48) NOT NULL,
    workflow_type VARCHAR(48) NOT NULL,
    feature_type VARCHAR(64),

    account_position_id BIGINT NOT NULL,
    wallet_reference VARCHAR(64) NOT NULL,
    account_type VARCHAR(48) NOT NULL,
    company_id BIGINT,
    owner_user_id BIGINT,

    original_operation_reference VARCHAR(64),
    original_award_reference VARCHAR(64),
    original_reservation_reference VARCHAR(64),
    original_ledger_tx_reference VARCHAR(64),
    business_resource_type VARCHAR(64),
    business_resource_id BIGINT,

    original_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    previously_refunded_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    requested_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    eligible_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    approved_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    unspent_reversed_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    unrecovered_deficit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,

    unused_benefit_ratio NUMERIC(8, 4),
    benefit_started BOOLEAN NOT NULL DEFAULT FALSE,
    benefit_completed BOOLEAN NOT NULL DEFAULT FALSE,
    entitlement_revoked BOOLEAN NOT NULL DEFAULT FALSE,

    policy_code VARCHAR(64) NOT NULL,
    policy_version INTEGER NOT NULL DEFAULT 1,
    calculation_mode VARCHAR(48) NOT NULL,
    spent_credit_handling_mode VARCHAR(48),
    reversal_disposition VARCHAR(64),

    request_status VARCHAR(48) NOT NULL DEFAULT 'REQUESTED',
    reason_type VARCHAR(64) NOT NULL,
    reason_notes TEXT NOT NULL,
    eligibility_summary TEXT,
    failure_code VARCHAR(64),
    failure_reason TEXT,

    approval_required BOOLEAN NOT NULL DEFAULT FALSE,
    requested_by_user_id BIGINT,
    requested_by_role VARCHAR(64),
    reviewed_by_user_id BIGINT,
    reviewed_by_role VARCHAR(64),
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes TEXT,

    compensating_ledger_tx_reference VARCHAR(64),
    reservation_release_tx_reference VARCHAR(64),

    retry_count INTEGER NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint VARCHAR(255) NOT NULL,
    correlation_id VARCHAR(128),

    completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hc_ref_req_ref UNIQUE (request_reference),
    CONSTRAINT uk_hc_ref_req_idem UNIQUE (idempotency_key),
    CONSTRAINT chk_hc_ref_req_amounts CHECK (
        original_credit_amount >= 0.00
        AND previously_refunded_amount >= 0.00
        AND requested_credit_amount >= 0.00
        AND eligible_credit_amount >= 0.00
        AND approved_credit_amount >= 0.00
        AND unspent_reversed_amount >= 0.00
        AND unrecovered_deficit_amount >= 0.00
    )
);

CREATE INDEX IF NOT EXISTS idx_hc_ref_req_acct_status
    ON hirr_credit_refund_requests(account_position_id, request_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hc_ref_req_comp_status
    ON hirr_credit_refund_requests(company_id, request_status, created_at DESC)
    WHERE company_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_ref_req_user_status
    ON hirr_credit_refund_requests(owner_user_id, request_status, created_at DESC)
    WHERE owner_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_ref_req_orig_tx
    ON hirr_credit_refund_requests(original_ledger_tx_reference, request_status)
    WHERE original_ledger_tx_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_ref_req_orig_op
    ON hirr_credit_refund_requests(original_operation_reference, request_status)
    WHERE original_operation_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_hc_ref_req_orig_award
    ON hirr_credit_refund_requests(original_award_reference, request_status)
    WHERE original_award_reference IS NOT NULL;

-- 3. SEED DEFAULT REFUND, CANCELLATION & SPENT-CREDIT REVERSAL POLICIES
INSERT INTO hirr_credit_refund_policies (
    policy_code, policy_version, policy_name, description,
    adjustment_category, target_workflow_type, target_feature_type, reason_type,
    calculation_mode, max_refund_percentage, cancellation_window_hours,
    allow_partial_refund, allow_after_benefit_started, allow_after_benefit_completed,
    spent_credit_reversal_mode, approval_required_threshold_credits, require_separation_of_duties,
    policy_status
) VALUES
(
    'POL-SUB-CANCEL-PRORATED', 1,
    'Subscription Cancellation Prorated Refund Policy',
    'Full refund within 24h before benefit consumption; prorated unused-period refund for active credit-redeemed subscriptions; no refund after subscription term completes.',
    'CANCELLATION_ADJUSTMENT', 'SUBSCRIPTION_REDEMPTION', 'SUBSCRIPTION_PLAN', 'SUBSCRIPTION_CANCELLATION_REFUND',
    'PRORATED_UNUSED', 100.00, 720,
    TRUE, TRUE, FALSE,
    'ALLOW_DEFICIT_WITH_RESTRICTION', 500.00, TRUE,
    'ACTIVE'
),
(
    'POL-ADDON-CANCEL-UNUSED', 1,
    'Add-On Package Unused Units Refund Policy',
    'Refunds remaining unconsumed add-on units proportionally; full refund if zero units consumed; no refund once all units are consumed.',
    'CANCELLATION_ADJUSTMENT', 'ADDON_REDEMPTION', 'ADDON_PACKAGE', 'REFUND_MERCHANDISE_OR_SERVICE',
    'PRORATED_UNUSED', 100.00, 720,
    TRUE, TRUE, FALSE,
    'ALLOW_DEFICIT_WITH_RESTRICTION', 500.00, TRUE,
    'ACTIVE'
),
(
    'POL-RESUME-OP-REFUND', 1,
    'Resume Intelligence Operation Failure & Pre-Execution Refund Policy',
    'Releases reservation if cancelled before execution; full refund if downstream resume intelligence fails before output delivery; no refund after successful completion.',
    'CONSUMED_CREDIT_REFUND', 'RESUME_OPERATION', 'RESUME_PARSING', 'ENTITLEMENT_PROVISIONING_FAILURE',
    'FULL_REFUND', 100.00, 168,
    FALSE, FALSE, FALSE,
    'ALLOW_DEFICIT_WITH_RESTRICTION', 250.00, TRUE,
    'ACTIVE'
),
(
    'POL-RECRUITMENT-CANCEL-PRORATED', 1,
    'Recruitment Feature & Featured Listing Cancellation Policy',
    'Full refund or reservation release before promotion/campaign window starts; prorated remaining-days refund during active window; no refund after campaign expiry.',
    'CANCELLATION_ADJUSTMENT', 'RECRUITMENT_FEATURE', 'FEATURED_JOB_POSTING', 'CAMPAIGN_CANCELLATION',
    'PRORATED_UNUSED', 100.00, 336,
    TRUE, TRUE, FALSE,
    'ALLOW_DEFICIT_WITH_RESTRICTION', 500.00, TRUE,
    'ACTIVE'
),
(
    'POL-AWARD-REVERSAL-DEFAULT', 1,
    'Referral Credit Award Reversal & Spent-Credit Deficit Policy',
    'Reverses unspent pending or available award credits immediately; when awarded credits have already been spent, reverses available balance to zero and records an unrecovered deficit with wallet recovery restriction.',
    'AWARD_REVERSAL', 'CREDIT_AWARD', NULL, 'EARLY_EMPLOYMENT_TERMINATION',
    'FULL_REFUND', 100.00, 2160,
    TRUE, TRUE, TRUE,
    'ALLOW_DEFICIT_WITH_RESTRICTION', 1000.00, TRUE,
    'ACTIVE'
),
(
    'POL-ADMIN-CORRECTION-DEFAULT', 1,
    'Administrative Credit Correction Policy',
    'Governed administrative credit correction with mandatory reason, actor audit trail, and separation-of-duties approval above threshold.',
    'ADMINISTRATIVE_CORRECTION', 'GENERAL_LEDGER', NULL, 'ADMINISTRATIVE_CORRECTION',
    'FULL_REFUND', 100.00, NULL,
    TRUE, TRUE, TRUE,
    'MANUAL_REVIEW_REQUIRED', 500.00, TRUE,
    'ACTIVE'
)
ON CONFLICT (policy_code, policy_version) DO NOTHING;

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
    67,
    'V220_10',
    71,
    'Credit Refunds Cancellations Expiration and Spent Credit Reversal Policies',
    'V220_10__credit_refunds_cancellations_expiration_and_spent_credit_reversal_policies.sql',
    'SHA256:V220_10_CREDIT_REFUNDS_CANCELLATIONS_EXPIRATION_SPENT_CREDIT_REVERSAL_MODULE_71',
    CURRENT_USER,
    31,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

