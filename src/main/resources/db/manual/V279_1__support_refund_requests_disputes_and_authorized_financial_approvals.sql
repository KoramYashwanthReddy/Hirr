-- =========================================================================
-- Migration: V279_1__support_refund_requests_disputes_and_authorized_financial_approvals.sql
-- Module 68: Refund Requests, Disputes & Authorized Financial Approval Workflows
-- System: Ultimate Enterprise Support System
-- Phase 14: Billing & Subscription Support
-- =========================================================================

-- 1. Support Refund Approval Policies Table
CREATE TABLE IF NOT EXISTS support_refund_approval_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    min_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    max_amount NUMERIC(12, 2),
    required_approval_levels INT NOT NULL DEFAULT 1,
    required_role VARCHAR(100) NOT NULL,
    separation_of_duties_enforced BOOLEAN NOT NULL DEFAULT TRUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_srap_policy_code ON support_refund_approval_policies(policy_code);
CREATE INDEX IF NOT EXISTS idx_srap_active ON support_refund_approval_policies(active);

-- 2. Support Refund Requests Table
CREATE TABLE IF NOT EXISTS support_refund_requests (
    id BIGSERIAL PRIMARY KEY,
    refund_request_reference VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    billing_case_id BIGINT,
    subscription_id BIGINT,
    invoice_id BIGINT,
    customer_id BIGINT,
    customer_type VARCHAR(50) DEFAULT 'INDIVIDUAL_USER',
    customer_name VARCHAR(255),
    customer_email VARCHAR(255),
    category VARCHAR(64) NOT NULL,
    customer_reason TEXT,
    internal_notes TEXT,
    requested_amount NUMERIC(12, 2) NOT NULL,
    approved_amount NUMERIC(12, 2),
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(40) NOT NULL DEFAULT 'SUBMITTED',
    eligibility_outcome VARCHAR(64) NOT NULL DEFAULT 'ELIGIBLE_FOR_REVIEW',
    eligibility_reasons TEXT,
    approval_policy_id BIGINT REFERENCES support_refund_approval_policies(id),
    required_approval_levels INT NOT NULL DEFAULT 1,
    current_approval_level INT NOT NULL DEFAULT 0,
    rejection_reason TEXT,
    cancellation_reason TEXT,
    requested_by_user_id VARCHAR(100) NOT NULL,
    requested_by_user_name VARCHAR(150),
    assigned_specialist_id VARCHAR(100),
    assigned_specialist_name VARCHAR(150),
    financial_refund_id BIGINT,
    provider_refund_id VARCHAR(150),
    executed_by VARCHAR(150),
    executed_at TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_srr_reference ON support_refund_requests(refund_request_reference);
CREATE INDEX IF NOT EXISTS idx_srr_transaction_id ON support_refund_requests(transaction_id);
CREATE INDEX IF NOT EXISTS idx_srr_billing_case_id ON support_refund_requests(billing_case_id);
CREATE INDEX IF NOT EXISTS idx_srr_customer_id ON support_refund_requests(customer_id);
CREATE INDEX IF NOT EXISTS idx_srr_status ON support_refund_requests(status);
CREATE INDEX IF NOT EXISTS idx_srr_category ON support_refund_requests(category);
CREATE INDEX IF NOT EXISTS idx_srr_created_at ON support_refund_requests(created_at);

-- 3. Support Refund Approvals Table
CREATE TABLE IF NOT EXISTS support_refund_approvals (
    id BIGSERIAL PRIMARY KEY,
    approval_reference VARCHAR(100) NOT NULL UNIQUE,
    refund_request_id BIGINT NOT NULL REFERENCES support_refund_requests(id) ON DELETE CASCADE,
    approval_level INT NOT NULL DEFAULT 1,
    approver_id VARCHAR(100) NOT NULL,
    approver_name VARCHAR(150) NOT NULL,
    approver_role VARCHAR(100) NOT NULL,
    decision VARCHAR(30) NOT NULL,
    decision_reason TEXT NOT NULL,
    policy_applied VARCHAR(100),
    decided_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sra_reference ON support_refund_approvals(approval_reference);
CREATE INDEX IF NOT EXISTS idx_sra_request_id ON support_refund_approvals(refund_request_id);
CREATE INDEX IF NOT EXISTS idx_sra_decision ON support_refund_approvals(decision);
CREATE INDEX IF NOT EXISTS idx_sra_approver ON support_refund_approvals(approver_id);

-- 4. Support Payment Disputes Table
CREATE TABLE IF NOT EXISTS support_payment_disputes (
    id BIGSERIAL PRIMARY KEY,
    dispute_reference VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    billing_case_id BIGINT,
    refund_request_id BIGINT REFERENCES support_refund_requests(id),
    category VARCHAR(64) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'OPEN',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    customer_statement TEXT NOT NULL,
    disputed_amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    assigned_investigator_id VARCHAR(100),
    assigned_investigator_name VARCHAR(150),
    findings_summary TEXT,
    resolution_outcome VARCHAR(64),
    resolution_summary TEXT,
    resolved_by VARCHAR(150),
    resolved_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_spd_reference ON support_payment_disputes(dispute_reference);
CREATE INDEX IF NOT EXISTS idx_spd_transaction_id ON support_payment_disputes(transaction_id);
CREATE INDEX IF NOT EXISTS idx_spd_billing_case_id ON support_payment_disputes(billing_case_id);
CREATE INDEX IF NOT EXISTS idx_spd_status ON support_payment_disputes(status);
CREATE INDEX IF NOT EXISTS idx_spd_category ON support_payment_disputes(category);

-- 5. Support Refund & Dispute Evidence Table
CREATE TABLE IF NOT EXISTS support_refund_dispute_evidence (
    id BIGSERIAL PRIMARY KEY,
    dispute_id BIGINT REFERENCES support_payment_disputes(id) ON DELETE CASCADE,
    refund_request_id BIGINT REFERENCES support_refund_requests(id) ON DELETE CASCADE,
    evidence_type VARCHAR(64) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    storage_path VARCHAR(500) NOT NULL,
    sanitized_description TEXT,
    uploaded_by_id VARCHAR(100) NOT NULL,
    uploaded_by_name VARCHAR(150) NOT NULL,
    uploaded_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_srde_dispute_id ON support_refund_dispute_evidence(dispute_id);
CREATE INDEX IF NOT EXISTS idx_srde_request_id ON support_refund_dispute_evidence(refund_request_id);

-- 6. Support Refund & Dispute Notes Table
CREATE TABLE IF NOT EXISTS support_refund_dispute_notes (
    id BIGSERIAL PRIMARY KEY,
    dispute_id BIGINT REFERENCES support_payment_disputes(id) ON DELETE CASCADE,
    refund_request_id BIGINT REFERENCES support_refund_requests(id) ON DELETE CASCADE,
    author_id VARCHAR(100) NOT NULL,
    author_name VARCHAR(150) NOT NULL,
    author_role VARCHAR(100) NOT NULL,
    note_type VARCHAR(40) NOT NULL DEFAULT 'INVESTIGATION',
    content TEXT NOT NULL,
    customer_visible BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_srdn_dispute_id ON support_refund_dispute_notes(dispute_id);
CREATE INDEX IF NOT EXISTS idx_srdn_request_id ON support_refund_dispute_notes(refund_request_id);

-- 7. Support Refund Audit Events Table
CREATE TABLE IF NOT EXISTS support_refund_audit_events (
    id BIGSERIAL PRIMARY KEY,
    refund_request_id BIGINT,
    dispute_id BIGINT,
    event_type VARCHAR(64) NOT NULL,
    from_status VARCHAR(40),
    to_status VARCHAR(40),
    actor_id VARCHAR(100) NOT NULL,
    actor_name VARCHAR(150) NOT NULL,
    action_summary TEXT NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_srae_request_id ON support_refund_audit_events(refund_request_id);
CREATE INDEX IF NOT EXISTS idx_srae_dispute_id ON support_refund_audit_events(dispute_id);
CREATE INDEX IF NOT EXISTS idx_srae_created_at ON support_refund_audit_events(created_at);

-- =========================================================================
-- Baseline Seed Data
-- =========================================================================

-- Tiered Approval Policies
INSERT INTO support_refund_approval_policies (
    id, policy_code, name, currency, min_amount, max_amount, required_approval_levels, required_role, separation_of_duties_enforced, active, created_at, updated_at
) VALUES 
(1, 'POL-REFUND-TIER-1', 'Tier 1 Standard Refund (Up to $100 / 5,000 INR)', 'USD', 0.00, 100.00, 1, 'ROLE_BILLING_SUPPORT_SPECIALIST', true, true, NOW(), NOW()),
(2, 'POL-REFUND-TIER-2', 'Tier 2 Manager Review ($100.01 to $1,000 / 50,000 INR)', 'USD', 100.01, 1000.00, 2, 'ROLE_SUPPORT_MANAGER', true, true, NOW(), NOW()),
(3, 'POL-REFUND-TIER-3', 'Tier 3 Executive Authority (Above $1,000)', 'USD', 1000.01, NULL, 3, 'ROLE_SUPPORT_ADMIN', true, true, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- Baseline Refund Request
INSERT INTO support_refund_requests (
    id, refund_request_reference, transaction_id, billing_case_id, customer_id, customer_name, customer_email,
    category, customer_reason, requested_amount, currency, status, eligibility_outcome,
    approval_policy_id, required_approval_levels, current_approval_level, requested_by_user_id, requested_by_user_name,
    created_at, updated_at
) VALUES (
    1, 'RREQ-2026-0001', 1, 1, 10, 'Alice Walker', 'alice.walker@acme.com',
    'DUPLICATE_PAYMENT', 'Customer was accidentally billed twice during subscription renewal.', 49.99, 'USD',
    'AWAITING_APPROVAL', 'ELIGIBLE_FOR_REVIEW', 1, 1, 0, '101', 'Support Lead',
    NOW(), NOW()
) ON CONFLICT (id) DO NOTHING;

-- Baseline Approval Record
INSERT INTO support_refund_approvals (
    id, approval_reference, refund_request_id, approval_level, approver_id, approver_name, approver_role,
    decision, decision_reason, policy_applied, decided_at
) VALUES (
    1, 'RAPPR-2026-0001', 1, 1, '102', 'Senior Billing Specialist', 'ROLE_BILLING_SUPPORT_SPECIALIST',
    'APPROVED', 'Verified duplicate payment entry on gateway ledger. Refund approved.', 'POL-REFUND-TIER-1',
    NOW()
) ON CONFLICT (id) DO NOTHING;

-- Baseline Payment Dispute
INSERT INTO support_payment_disputes (
    id, dispute_reference, transaction_id, billing_case_id, refund_request_id,
    category, status, priority, customer_statement, disputed_amount, currency,
    assigned_investigator_id, assigned_investigator_name, findings_summary,
    created_at, updated_at
) VALUES (
    1, 'PDISP-2026-0001', 1, 1, 1,
    'DUPLICATE_CHARGE', 'UNDER_INVESTIGATION', 'HIGH',
    'Customer disputes second charge of $49.99 for monthly plan renewal.', 49.99, 'USD',
    '101', 'Support Lead', 'Initial investigation confirmed two successful charges within 3 minutes.',
    NOW(), NOW()
) ON CONFLICT (id) DO NOTHING;

-- Baseline Dispute Note
INSERT INTO support_refund_dispute_notes (
    id, dispute_id, refund_request_id, author_id, author_name, author_role, note_type, content, customer_visible, created_at
) VALUES (
    1, 1, 1, '101', 'Support Lead', 'BILLING_SUPPORT_SPECIALIST', 'INVESTIGATION',
    'Cross-referenced with payment gateway logs. Duplicate charge confirmed.', false, NOW()
) ON CONFLICT (id) DO NOTHING;

-- Baseline Audit Event
INSERT INTO support_refund_audit_events (
    id, refund_request_id, dispute_id, event_type, from_status, to_status, actor_id, actor_name, action_summary, metadata_json, created_at
) VALUES (
    1, 1, 1, 'DISPUTE_OPENED', NULL, 'OPEN', '101', 'Support Lead',
    'Dispute opened and linked to refund request RREQ-2026-0001', '{"disputeRef": "PDISP-2026-0001"}', NOW()
) ON CONFLICT (id) DO NOTHING;

-- Reset sequences
SELECT setval('support_refund_approval_policies_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_refund_approval_policies));
SELECT setval('support_refund_requests_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_refund_requests));
SELECT setval('support_refund_approvals_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_refund_approvals));
SELECT setval('support_payment_disputes_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_payment_disputes));
SELECT setval('support_refund_dispute_evidence_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_refund_dispute_evidence));
SELECT setval('support_refund_dispute_notes_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_refund_dispute_notes));
SELECT setval('support_refund_audit_events_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_refund_audit_events));
