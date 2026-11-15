-- =============================================================================
-- Migration: V277_1__support_billing_support_service_and_subscription_case_management.sql
-- Module: 66 of 120 (Billing Support Service & Subscription Case Management)
-- Description: Creates persistent storage for billing support cases, investigations,
--              refund inquiries, escalations, internal notes, customer communications,
--              and audit events.
-- =============================================================================

-- 1. Master Billing Support Cases Table
CREATE TABLE IF NOT EXISTS support_billing_cases (
    id BIGSERIAL PRIMARY KEY,
    case_id VARCHAR(64) NOT NULL UNIQUE,
    case_reference VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(64),
    category VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    summary TEXT,
    user_id BIGINT,
    user_email VARCHAR(255),
    user_name VARCHAR(255),
    company_id BIGINT,
    company_name VARCHAR(255),
    subscription_id BIGINT,
    subscription_reference VARCHAR(64),
    invoice_id BIGINT,
    invoice_number VARCHAR(100),
    transaction_id BIGINT,
    transaction_no VARCHAR(100),
    status VARCHAR(40) NOT NULL DEFAULT 'OPEN',
    priority VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    severity VARCHAR(30) NOT NULL DEFAULT 'MODERATE',
    assigned_specialist_id VARCHAR(64),
    assigned_specialist_name VARCHAR(255),
    assigned_team_id VARCHAR(64),
    assigned_team_name VARCHAR(255),
    resolution_outcome VARCHAR(64),
    resolution_notes TEXT,
    resolved_by_id VARCHAR(64),
    resolved_by_name VARCHAR(255),
    resolved_at TIMESTAMP,
    escalation_reason VARCHAR(255),
    escalated_to_team VARCHAR(64),
    escalated_at TIMESTAMP,
    last_activity_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sla_due_at TIMESTAMP,
    created_by_id VARCHAR(64) NOT NULL,
    created_by_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbc_case_id ON support_billing_cases(case_id);
CREATE INDEX IF NOT EXISTS idx_sbc_case_ref ON support_billing_cases(case_reference);
CREATE INDEX IF NOT EXISTS idx_sbc_ticket_ref ON support_billing_cases(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sbc_category ON support_billing_cases(category);
CREATE INDEX IF NOT EXISTS idx_sbc_user_id ON support_billing_cases(user_id);
CREATE INDEX IF NOT EXISTS idx_sbc_company_id ON support_billing_cases(company_id);
CREATE INDEX IF NOT EXISTS idx_sbc_sub_id ON support_billing_cases(subscription_id);
CREATE INDEX IF NOT EXISTS idx_sbc_status ON support_billing_cases(status);
CREATE INDEX IF NOT EXISTS idx_sbc_priority ON support_billing_cases(priority);
CREATE INDEX IF NOT EXISTS idx_sbc_specialist ON support_billing_cases(assigned_specialist_id);
CREATE INDEX IF NOT EXISTS idx_sbc_created_at ON support_billing_cases(created_at DESC);

-- 2. Billing Diagnostic Investigations Table
CREATE TABLE IF NOT EXISTS support_billing_investigations (
    id BIGSERIAL PRIMARY KEY,
    investigation_reference VARCHAR(64) NOT NULL UNIQUE,
    case_id BIGINT NOT NULL REFERENCES support_billing_cases(id) ON DELETE CASCADE,
    investigation_type VARCHAR(64) NOT NULL,
    diagnostic_findings TEXT NOT NULL,
    discrepancy_details TEXT,
    recommended_action VARCHAR(255),
    corrective_action_executed BOOLEAN DEFAULT FALSE,
    action_result_summary TEXT,
    investigator_id VARCHAR(64) NOT NULL,
    investigator_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbinv_case_id ON support_billing_investigations(case_id);
CREATE INDEX IF NOT EXISTS idx_sbinv_type ON support_billing_investigations(investigation_type);
CREATE INDEX IF NOT EXISTS idx_sbinv_created_at ON support_billing_investigations(created_at DESC);

-- 3. Controlled Refund Inquiries Table
CREATE TABLE IF NOT EXISTS support_billing_refund_inquiries (
    id BIGSERIAL PRIMARY KEY,
    inquiry_reference VARCHAR(64) NOT NULL UNIQUE,
    case_id BIGINT NOT NULL REFERENCES support_billing_cases(id) ON DELETE CASCADE,
    transaction_id BIGINT,
    transaction_no VARCHAR(100),
    requested_amount NUMERIC(15, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    refund_reason VARCHAR(255) NOT NULL,
    customer_justification TEXT,
    inquiry_status VARCHAR(40) NOT NULL DEFAULT 'SUBMITTED',
    eligibility_check_passed BOOLEAN DEFAULT TRUE,
    eligibility_notes TEXT,
    financial_escalation_reference VARCHAR(64),
    financial_approver_id VARCHAR(64),
    financial_approver_name VARCHAR(255),
    billing_refund_id BIGINT,
    billing_refund_no VARCHAR(100),
    created_by_id VARCHAR(64) NOT NULL,
    created_by_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbrfi_case_id ON support_billing_refund_inquiries(case_id);
CREATE INDEX IF NOT EXISTS idx_sbrfi_tx_id ON support_billing_refund_inquiries(transaction_id);
CREATE INDEX IF NOT EXISTS idx_sbrfi_status ON support_billing_refund_inquiries(inquiry_status);
CREATE INDEX IF NOT EXISTS idx_sbrfi_created_at ON support_billing_refund_inquiries(created_at DESC);

-- 4. Billing Escalations Table
CREATE TABLE IF NOT EXISTS support_billing_escalations (
    id BIGSERIAL PRIMARY KEY,
    escalation_reference VARCHAR(64) NOT NULL UNIQUE,
    case_id BIGINT NOT NULL REFERENCES support_billing_cases(id) ON DELETE CASCADE,
    escalation_type VARCHAR(64) NOT NULL,
    target_team VARCHAR(64) NOT NULL,
    reason TEXT NOT NULL,
    blocker_details TEXT,
    evidence_references TEXT,
    escalation_status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    resolution_notes TEXT,
    escalated_by_id VARCHAR(64) NOT NULL,
    escalated_by_name VARCHAR(255) NOT NULL,
    handled_by_id VARCHAR(64),
    handled_by_name VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbesc_case_id ON support_billing_escalations(case_id);
CREATE INDEX IF NOT EXISTS idx_sbesc_status ON support_billing_escalations(escalation_status);
CREATE INDEX IF NOT EXISTS idx_sbesc_target_team ON support_billing_escalations(target_team);
CREATE INDEX IF NOT EXISTS idx_sbesc_created_at ON support_billing_escalations(created_at DESC);

-- 5. Confidential Internal Notes Table
CREATE TABLE IF NOT EXISTS support_billing_internal_notes (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES support_billing_cases(id) ON DELETE CASCADE,
    author_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    author_role VARCHAR(64) NOT NULL,
    note_text TEXT NOT NULL,
    is_confidential BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbin_case_id ON support_billing_internal_notes(case_id);
CREATE INDEX IF NOT EXISTS idx_sbin_created_at ON support_billing_internal_notes(created_at DESC);

-- 6. Customer Communications Table
CREATE TABLE IF NOT EXISTS support_billing_communications (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES support_billing_cases(id) ON DELETE CASCADE,
    sender_type VARCHAR(30) NOT NULL,
    sender_id VARCHAR(64) NOT NULL,
    sender_name VARCHAR(255) NOT NULL,
    message_text TEXT NOT NULL,
    is_visible_to_customer BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbcom_case_id ON support_billing_communications(case_id);
CREATE INDEX IF NOT EXISTS idx_sbcom_created_at ON support_billing_communications(created_at DESC);

-- 7. Audit Event Stream Table
CREATE TABLE IF NOT EXISTS support_billing_case_events (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES support_billing_cases(id) ON DELETE CASCADE,
    event_type VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbev_case_id ON support_billing_case_events(case_id);
CREATE INDEX IF NOT EXISTS idx_sbev_event_type ON support_billing_case_events(event_type);
CREATE INDEX IF NOT EXISTS idx_sbev_created_at ON support_billing_case_events(created_at DESC);

-- =============================================================================
-- BASELINE SEED DATA
-- =============================================================================
INSERT INTO support_billing_cases (
    id, case_id, case_reference, ticket_reference, category, title, summary,
    user_id, user_email, user_name, company_id, company_name,
    subscription_id, subscription_reference, invoice_id, invoice_number,
    transaction_id, transaction_no, status, priority, severity,
    assigned_specialist_id, assigned_specialist_name, assigned_team_id, assigned_team_name,
    resolution_outcome, resolution_notes, resolved_by_id, resolved_by_name, resolved_at,
    escalation_reason, escalated_to_team, escalated_at,
    last_activity_at, sla_due_at, created_by_id, created_by_name, created_at, updated_at
) VALUES (
    1, 'BCASE-2026-0001', 'BC-88F4A219', 'HIRR-7821A9', 'PAYMENT_FAILURE',
    'Enterprise renewal card charge failed with gateway timeout',
    'Customer Acme Corp reported their annual subscription renewal payment failed while card was charged or pending on gateway statement.',
    101, 'finance@acmecorp.com', 'Sarah Connor', 501, 'Acme Corporation',
    1001, 'SUB-ACM-2025', 2001, 'INV-2026-0098',
    3001, 'TXN-99824-FAIL', 'INVESTIGATING', 'HIGH', 'HIGH',
    'agent-sarah-102', 'Sarah Billing Specialist', 'team-billing-ops', 'Billing Operations Specialist Queue',
    NULL, NULL, NULL, NULL, NULL,
    NULL, NULL, NULL,
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '4 hours',
    'cust-101', 'Sarah Connor', CURRENT_TIMESTAMP - INTERVAL '2 hours', CURRENT_TIMESTAMP
) ON CONFLICT (case_id) DO NOTHING;

INSERT INTO support_billing_investigations (
    id, investigation_reference, case_id, investigation_type, diagnostic_findings,
    discrepancy_details, recommended_action, corrective_action_executed, action_result_summary,
    investigator_id, investigator_name, created_at
) VALUES (
    1, 'BINV-2026-0001', 1, 'PAYMENT_AUDIT',
    'Payment gateway returned GATEWAY_TIMEOUT on attempt 1. No secondary capture recorded in billing_payment_transactions.',
    'Gateway authorization holds $1,200 pending customer bank clearance. Local transaction marked FAILED.',
    'Wait for webhook reconciliation or trigger manual gateway sync once hold expires.',
    FALSE, 'Awaiting customer bank settlement verification',
    'agent-sarah-102', 'Sarah Billing Specialist', CURRENT_TIMESTAMP - INTERVAL '1 hour'
) ON CONFLICT (investigation_reference) DO NOTHING;

INSERT INTO support_billing_refund_inquiries (
    id, inquiry_reference, case_id, transaction_id, transaction_no,
    requested_amount, currency, refund_reason, customer_justification,
    inquiry_status, eligibility_check_passed, eligibility_notes,
    financial_escalation_reference, financial_approver_id, financial_approver_name,
    billing_refund_id, billing_refund_no, created_by_id, created_by_name, created_at, updated_at
) VALUES (
    1, 'BRFINQ-2026-0001', 1, 3001, 'TXN-99824-FAIL',
    1200.00, 'USD', 'DUPLICATE_OR_FAILED_CHARGE',
    'Customer requests release of pending authorization hold if capture will not proceed.',
    'UNDER_REVIEW', TRUE, 'Transaction is eligible for void / authorization cancellation.',
    NULL, NULL, NULL, NULL, NULL,
    'agent-sarah-102', 'Sarah Billing Specialist', CURRENT_TIMESTAMP - INTERVAL '45 minutes', CURRENT_TIMESTAMP
) ON CONFLICT (inquiry_reference) DO NOTHING;

INSERT INTO support_billing_internal_notes (
    id, case_id, author_id, author_name, author_role, note_text, is_confidential, created_at
) VALUES (
    1, 1, 'agent-sarah-102', 'Sarah Billing Specialist', 'BILLING_SUPPORT_SPECIALIST',
    'Verified gateway transaction log with payment ops. Authorization hold will expire automatically in 48 hours unless captured.',
    TRUE, CURRENT_TIMESTAMP - INTERVAL '30 minutes'
) ON CONFLICT DO NOTHING;

INSERT INTO support_billing_communications (
    id, case_id, sender_type, sender_id, sender_name, message_text, is_visible_to_customer, created_at
) VALUES (
    1, 1, 'AGENT', 'agent-sarah-102', 'Sarah Billing Specialist',
    'Hello Sarah, we have reviewed your transaction TXN-99824-FAIL. The pending charge is an authorization hold from the initial attempt that will clear within 1-2 business days. Your subscription remains active in grace period.',
    TRUE, CURRENT_TIMESTAMP - INTERVAL '20 minutes'
) ON CONFLICT DO NOTHING;

INSERT INTO support_billing_case_events (
    id, case_id, event_type, description, actor_id, actor_name, metadata_json, created_at
) VALUES (
    1, 1, 'CASE_CREATED', 'Billing support case created for renewal payment failure.',
    'cust-101', 'Sarah Connor', '{"category":"PAYMENT_FAILURE","priority":"HIGH"}', CURRENT_TIMESTAMP - INTERVAL '2 hours'
) ON CONFLICT DO NOTHING;

-- Reset sequences to prevent collision on new inserts
SELECT setval('support_billing_cases_id_seq', COALESCE((SELECT MAX(id) FROM support_billing_cases), 1));
SELECT setval('support_billing_investigations_id_seq', COALESCE((SELECT MAX(id) FROM support_billing_investigations), 1));
SELECT setval('support_billing_refund_inquiries_id_seq', COALESCE((SELECT MAX(id) FROM support_billing_refund_inquiries), 1));
SELECT setval('support_billing_escalations_id_seq', COALESCE((SELECT MAX(id) FROM support_billing_escalations), 1));
SELECT setval('support_billing_internal_notes_id_seq', COALESCE((SELECT MAX(id) FROM support_billing_internal_notes), 1));
SELECT setval('support_billing_communications_id_seq', COALESCE((SELECT MAX(id) FROM support_billing_communications), 1));
SELECT setval('support_billing_case_events_id_seq', COALESCE((SELECT MAX(id) FROM support_billing_case_events), 1));

