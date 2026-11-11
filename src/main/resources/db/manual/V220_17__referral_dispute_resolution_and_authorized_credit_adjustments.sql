-- =============================================================================
-- Module 87: Referral Dispute Resolution & Authorized Credit Adjustment Workflow
-- Migration: V220_17__referral_dispute_resolution_and_authorized_credit_adjustments.sql
-- =============================================================================

-- 1. Referral Disputes
CREATE TABLE IF NOT EXISTS referral_disputes (
    id BIGSERIAL PRIMARY KEY,
    dispute_reference VARCHAR(64) NOT NULL UNIQUE,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id),
    credit_award_id BIGINT NULL REFERENCES referral_credit_award_records(id),
    credit_award_reference VARCHAR(64) NULL,
    wallet_reference VARCHAR(64) NULL,
    account_position_id BIGINT NULL REFERENCES hirr_credit_account_positions(id),
    company_id BIGINT NOT NULL,
    submitter_user_id BIGINT NOT NULL,
    submitter_email VARCHAR(150) NULL,
    submitter_role VARCHAR(64) NULL,
    dispute_category VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SUBMITTED',
    dispute_reason TEXT NOT NULL,
    expected_credits NUMERIC(16, 2) NULL,
    actual_credits NUMERIC(16, 2) NULL,
    assigned_to_user_id BIGINT NULL,
    assigned_to_email VARCHAR(150) NULL,
    assigned_at TIMESTAMP NULL,
    resolution_outcome VARCHAR(64) NULL,
    resolution_rationale TEXT NULL,
    resolved_by_user_id BIGINT NULL,
    resolved_at TIMESTAMP NULL,
    closed_by_user_id BIGINT NULL,
    closed_at TIMESTAMP NULL,
    reopened_count INT NOT NULL DEFAULT 0,
    last_reopened_at TIMESTAMP NULL,
    adjustment_required BOOLEAN NOT NULL DEFAULT FALSE,
    adjustment_id BIGINT NULL,
    adjustment_reference VARCHAR(64) NULL,
    adjustment_status VARCHAR(32) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_dispute_ref ON referral_disputes(dispute_reference);
CREATE INDEX IF NOT EXISTS idx_ref_dispute_sub_id ON referral_disputes(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_dispute_award_id ON referral_disputes(credit_award_id);
CREATE INDEX IF NOT EXISTS idx_ref_dispute_company ON referral_disputes(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_dispute_submitter ON referral_disputes(submitter_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_dispute_status ON referral_disputes(status);
CREATE INDEX IF NOT EXISTS idx_ref_dispute_assigned ON referral_disputes(assigned_to_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_dispute_created_at ON referral_disputes(created_at DESC);

-- 2. Referral Credit Adjustments (Separate financial entity from dispute)
CREATE TABLE IF NOT EXISTS referral_credit_adjustments (
    id BIGSERIAL PRIMARY KEY,
    adjustment_reference VARCHAR(64) NOT NULL UNIQUE,
    dispute_id BIGINT NOT NULL REFERENCES referral_disputes(id) ON DELETE CASCADE,
    dispute_reference VARCHAR(64) NOT NULL,
    target_account_position_id BIGINT NOT NULL REFERENCES hirr_credit_account_positions(id),
    target_wallet_reference VARCHAR(64) NOT NULL,
    target_account_type VARCHAR(48) NOT NULL,
    target_user_id BIGINT NULL,
    target_company_id BIGINT NULL,
    adjustment_type VARCHAR(64) NOT NULL,
    credit_delta NUMERIC(16, 2) NOT NULL,
    increase_balance BOOLEAN NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    reason TEXT NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    requested_by_user_id BIGINT NOT NULL,
    requested_by_role VARCHAR(64) NULL,
    authorized_by_user_id BIGINT NULL,
    authorized_at TIMESTAMP NULL,
    executed_by_user_id BIGINT NULL,
    executed_at TIMESTAMP NULL,
    ledger_transaction_reference VARCHAR(64) NULL,
    failure_reason TEXT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_cred_adj_ref ON referral_credit_adjustments(adjustment_reference);
CREATE INDEX IF NOT EXISTS idx_ref_cred_adj_dispute ON referral_credit_adjustments(dispute_id);
CREATE INDEX IF NOT EXISTS idx_ref_cred_adj_wallet ON referral_credit_adjustments(target_wallet_reference);
CREATE INDEX IF NOT EXISTS idx_ref_cred_adj_status ON referral_credit_adjustments(status);
CREATE INDEX IF NOT EXISTS idx_ref_cred_adj_ledger_tx ON referral_credit_adjustments(ledger_transaction_reference);

-- 3. Referral Dispute Messages (Notes, information requests and responses)
CREATE TABLE IF NOT EXISTS referral_dispute_messages (
    id BIGSERIAL PRIMARY KEY,
    dispute_id BIGINT NOT NULL REFERENCES referral_disputes(id) ON DELETE CASCADE,
    sender_user_id BIGINT NOT NULL,
    sender_email VARCHAR(150) NULL,
    sender_role VARCHAR(64) NULL,
    message_type VARCHAR(32) NOT NULL DEFAULT 'NOTE',
    message_text TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_disp_msg_dispute ON referral_dispute_messages(dispute_id);
CREATE INDEX IF NOT EXISTS idx_ref_disp_msg_created ON referral_dispute_messages(created_at ASC);

-- 4. Referral Dispute Audits (Immutable event history)
CREATE TABLE IF NOT EXISTS referral_dispute_audits (
    id BIGSERIAL PRIMARY KEY,
    dispute_id BIGINT NOT NULL REFERENCES referral_disputes(id) ON DELETE CASCADE,
    dispute_reference VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64) NULL,
    new_state VARCHAR(64) NULL,
    operator_user_id BIGINT NOT NULL,
    operator_role VARCHAR(64) NULL,
    reason TEXT NULL,
    related_reference VARCHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_disp_audit_dispute ON referral_dispute_audits(dispute_id);
CREATE INDEX IF NOT EXISTS idx_ref_disp_audit_created ON referral_dispute_audits(created_at DESC);

