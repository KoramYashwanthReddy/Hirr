-- =============================================================================
-- HirrApp Enterprise Referral Governance & Audit Architecture
-- Module 90: Administrative Separation of Duties, Dual-Control Approvals & Privileged Action Governance
-- Script: V220_20__administrative_separation_of_duties_and_dual_control.sql
-- =============================================================================

-- 1. Privileged Action Approval Requests Table
CREATE TABLE IF NOT EXISTS privileged_action_approval_requests (
    id BIGSERIAL PRIMARY KEY,
    request_reference VARCHAR(64) NOT NULL UNIQUE,
    action_type VARCHAR(64) NOT NULL,
    action_category VARCHAR(64) NOT NULL,
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    company_id BIGINT,
    target_entity_type VARCHAR(64) NOT NULL,
    target_entity_id VARCHAR(128) NOT NULL,
    target_entity_reference VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL',
    requester_user_id BIGINT NOT NULL,
    requester_email VARCHAR(255) NOT NULL,
    requester_role VARCHAR(64) NOT NULL,
    request_reason TEXT NOT NULL,
    proposed_payload_json TEXT,
    payload_fingerprint_sha256 VARCHAR(64) NOT NULL,
    approver_user_id BIGINT,
    approver_email VARCHAR(255),
    approver_role VARCHAR(64),
    decision_reason TEXT,
    decided_at TIMESTAMP,
    executed_by_user_id BIGINT,
    executed_at TIMESTAMP,
    execution_result_summary TEXT,
    execution_error_code VARCHAR(64),
    expires_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 2. Indexes for Privileged Action Approval Requests
CREATE INDEX IF NOT EXISTS idx_priv_approval_status
    ON privileged_action_approval_requests (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_priv_approval_comp_status
    ON privileged_action_approval_requests (company_id, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_priv_approval_requester
    ON privileged_action_approval_requests (requester_user_id, status);

CREATE INDEX IF NOT EXISTS idx_priv_approval_approver
    ON privileged_action_approval_requests (approver_user_id, status);

CREATE INDEX IF NOT EXISTS idx_priv_approval_action
    ON privileged_action_approval_requests (action_type, status);

CREATE INDEX IF NOT EXISTS idx_priv_approval_expires
    ON privileged_action_approval_requests (expires_at)
    WHERE status = 'PENDING_APPROVAL';

-- 3. Privileged Action Decision History Table (Append-only audit trail)
CREATE TABLE IF NOT EXISTS privileged_action_decision_history (
    id BIGSERIAL PRIMARY KEY,
    approval_request_id BIGINT NOT NULL,
    request_reference VARCHAR(64) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64) NOT NULL,
    decision_notes TEXT,
    occurred_at TIMESTAMP NOT NULL DEFAULT NOW(),
    client_ip VARCHAR(64),
    user_agent VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_priv_dec_hist_req
    ON privileged_action_decision_history (approval_request_id, occurred_at ASC);

CREATE INDEX IF NOT EXISTS idx_priv_dec_hist_actor
    ON privileged_action_decision_history (actor_user_id, occurred_at DESC);

-- 4. Extend referral_audit_events table with dual-control references
ALTER TABLE referral_audit_events
    ADD COLUMN IF NOT EXISTS approval_request_reference VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_ref_audit_approval_ref
    ON referral_audit_events (approval_request_reference)
    WHERE approval_request_reference IS NOT NULL;

