-- =========================================================================
-- Migration V281_1: Support Billing Audit Trails, Financial Case Reporting & Resolution Verification
-- Module 70 (Phase 14 Capstone) - Ultimate Enterprise Support System
-- =========================================================================

-- 1. Table: support_case_verifications
CREATE TABLE IF NOT EXISTS support_case_verifications (
    id BIGSERIAL PRIMARY KEY,
    verification_reference VARCHAR(100) NOT NULL UNIQUE,
    billing_case_id BIGINT NOT NULL,
    case_reference VARCHAR(64) NOT NULL,
    case_category VARCHAR(64) NOT NULL,
    resolution_summary TEXT NOT NULL,
    resolution_category VARCHAR(64),
    submitted_by_id VARCHAR(64) NOT NULL,
    submitted_by_name VARCHAR(255) NOT NULL,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verifying_actor_id VARCHAR(64),
    verifying_actor_name VARCHAR(255),
    verified_at TIMESTAMP,
    verification_status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    verification_outcome VARCHAR(64),
    failure_reason TEXT,
    related_transaction_id BIGINT,
    related_refund_id BIGINT,
    related_dispute_id BIGINT,
    related_subscription_id BIGINT,
    related_reconciliation_id BIGINT,
    attempt_number INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_scv_case_id ON support_case_verifications(billing_case_id);
CREATE INDEX IF NOT EXISTS idx_scv_case_ref ON support_case_verifications(case_reference);
CREATE INDEX IF NOT EXISTS idx_scv_status ON support_case_verifications(verification_status);
CREATE INDEX IF NOT EXISTS idx_scv_submitted_by ON support_case_verifications(submitted_by_id);
CREATE INDEX IF NOT EXISTS idx_scv_created_at ON support_case_verifications(created_at DESC);

-- 2. Table: support_case_verification_checks
CREATE TABLE IF NOT EXISTS support_case_verification_checks (
    id BIGSERIAL PRIMARY KEY,
    verification_id BIGINT NOT NULL REFERENCES support_case_verifications(id) ON DELETE CASCADE,
    check_type VARCHAR(64) NOT NULL,
    expected_condition TEXT NOT NULL,
    observed_condition TEXT NOT NULL,
    check_result VARCHAR(32) NOT NULL,
    source_reference VARCHAR(100),
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_scvc_verification_id ON support_case_verification_checks(verification_id);
CREATE INDEX IF NOT EXISTS idx_scvc_check_type ON support_case_verification_checks(check_type);
CREATE INDEX IF NOT EXISTS idx_scvc_check_result ON support_case_verification_checks(check_result);

-- 3. Table: support_billing_consolidated_audits
CREATE TABLE IF NOT EXISTS support_billing_consolidated_audits (
    id BIGSERIAL PRIMARY KEY,
    billing_case_id BIGINT,
    case_reference VARCHAR(64),
    verification_id BIGINT,
    event_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    action_summary TEXT NOT NULL,
    from_status VARCHAR(40),
    to_status VARCHAR(40),
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbca_case_id ON support_billing_consolidated_audits(billing_case_id);
CREATE INDEX IF NOT EXISTS idx_sbca_case_ref ON support_billing_consolidated_audits(case_reference);
CREATE INDEX IF NOT EXISTS idx_sbca_verification_id ON support_billing_consolidated_audits(verification_id);
CREATE INDEX IF NOT EXISTS idx_sbca_event_type ON support_billing_consolidated_audits(event_type);
CREATE INDEX IF NOT EXISTS idx_sbca_created_at ON support_billing_consolidated_audits(created_at DESC);

-- 4. Baseline Seed Records
INSERT INTO support_case_verifications (
    id, verification_reference, billing_case_id, case_reference, case_category,
    resolution_summary, resolution_category, submitted_by_id, submitted_by_name,
    submitted_at, verifying_actor_id, verifying_actor_name, verified_at,
    verification_status, verification_outcome, failure_reason,
    related_transaction_id, related_refund_id, attempt_number, created_at, updated_at
) VALUES (
    1, 'BVR-2026-0001', 1, 'BC-2026-0001', 'PAYMENT_FAILURE',
    'Customer payment retry confirmed succeeded via payment gateway and invoice marked paid.',
    'PAYMENT_CONFIRMED', '101', 'support.agent@hyrrapp.com',
    CURRENT_TIMESTAMP - INTERVAL '2 days', '102', 'support.manager@hyrrapp.com', CURRENT_TIMESTAMP - INTERVAL '1 day',
    'VERIFIED', 'CONFIRMED_SUCCESSFUL', NULL,
    1, NULL, 1, CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_case_verification_checks (
    id, verification_id, check_type, expected_condition, observed_condition,
    check_result, source_reference, details, created_at
) VALUES (
    1, 1, 'TRANSACTION_STATUS_CHECK', 'Transaction status must be SUCCEEDED', 'Transaction status is SUCCEEDED (amount: $49.99 USD)',
    'PASS', 'TXN-10001', 'Verified against authoritative payment gateway records', CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_billing_consolidated_audits (
    id, billing_case_id, case_reference, verification_id, event_type,
    actor_id, actor_name, action_summary, from_status, to_status, metadata_json, created_at
) VALUES (
    1, 1, 'BC-2026-0001', 1, 'VERIFICATION_SUCCEEDED',
    '102', 'support.manager@hyrrapp.com', 'Resolution verified: Transaction SUCCEEDED',
    'RESOLUTION_SUBMITTED', 'VERIFIED', '{"checksPassed":1,"checksFailed":0}', CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (id) DO NOTHING;

SELECT setval('support_case_verifications_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_case_verifications));
SELECT setval('support_case_verification_checks_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_case_verification_checks));
SELECT setval('support_billing_consolidated_audits_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_billing_consolidated_audits));
