-- =============================================================================
-- HIRRAPP MODULE 64: Credit Reservation, Consumption, Release & Reversal Engine
-- Version: V220_3
-- Module: 64 of 99 (Phase 7 — Hirr Credits Wallet, Redemption & Reward Management)
-- Description:
--   1. Table hirr_credit_reservations to track temporary holds of available
--      credits for checkout, entitlement activations, and recruitment features.
--   2. Strict uniqueness and idempotency constraints on reservation reference
--      and idempotency key.
--   3. Partial and composite indexes for fast wallet balance resolution,
--      active reservation lookup, expiration sweeps, and tenant isolation.
--   4. Schema migration registry entry for Module 64 (V220_3).
-- =============================================================================

CREATE TABLE IF NOT EXISTS hirr_credit_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_reference VARCHAR(64) NOT NULL,
    account_position_id BIGINT NOT NULL,
    wallet_reference VARCHAR(64) NOT NULL,
    account_type VARCHAR(48) NOT NULL,
    owner_user_id BIGINT,
    company_id BIGINT,
    reserved_credit_amount NUMERIC(16, 2) NOT NULL,
    consumed_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    released_credit_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    reservation_state VARCHAR(32) NOT NULL DEFAULT 'RESERVED',
    feature_type VARCHAR(64),
    business_operation_type VARCHAR(64) NOT NULL,
    business_operation_reference VARCHAR(128),
    reservation_notes TEXT,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    consumed_at TIMESTAMP WITHOUT TIME ZONE,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    reservation_tx_reference VARCHAR(64),
    consumption_tx_reference VARCHAR(64),
    release_tx_reference VARCHAR(64),
    idempotency_key VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128),
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_hirr_cred_res_ref UNIQUE (reservation_reference),
    CONSTRAINT uk_hirr_cred_res_idem UNIQUE (idempotency_key),
    CONSTRAINT fk_hirr_cred_res_acct_pos FOREIGN KEY (account_position_id) REFERENCES hirr_credit_account_positions(id) ON DELETE RESTRICT,
    CONSTRAINT chk_hirr_cred_res_amount CHECK (reserved_credit_amount > 0),
    CONSTRAINT chk_hirr_cred_res_consumed CHECK (consumed_credit_amount >= 0),
    CONSTRAINT chk_hirr_cred_res_released CHECK (released_credit_amount >= 0),
    CONSTRAINT chk_hirr_cred_res_bounds CHECK (consumed_credit_amount + released_credit_amount <= reserved_credit_amount)
);

-- Indexes for performance, batch sweeps, and queries
CREATE INDEX IF NOT EXISTS idx_hirr_cred_res_acct_state
    ON hirr_credit_reservations(account_position_id, reservation_state);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_res_comp_state
    ON hirr_credit_reservations(company_id, reservation_state);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_res_user_state
    ON hirr_credit_reservations(owner_user_id, reservation_state);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_res_active_expiry
    ON hirr_credit_reservations(reservation_state, expires_at)
    WHERE reservation_state = 'RESERVED';

CREATE INDEX IF NOT EXISTS idx_hirr_cred_res_biz_op
    ON hirr_credit_reservations(business_operation_type, business_operation_reference);

CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_res_active_biz_op
    ON hirr_credit_reservations(account_position_id, business_operation_type, business_operation_reference)
    WHERE reservation_state = 'RESERVED' AND business_operation_reference IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_res_cons_tx
    ON hirr_credit_reservations(consumption_tx_reference)
    WHERE consumption_tx_reference IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_res_rel_tx
    ON hirr_credit_reservations(release_tx_reference)
    WHERE release_tx_reference IS NOT NULL;

-- Register migration in referral_schema_migrations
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
    60,
    'V220_3',
    64,
    'Credit Reservation Consumption Release and Reversal Engine',
    'V220_3__credit_reservation_consumption_and_reversals.sql',
    'SHA256:V220_3_CREDIT_RESERVATION_CONSUMPTION_REVERSAL_MODULE_64',
    CURRENT_USER,
    22,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

