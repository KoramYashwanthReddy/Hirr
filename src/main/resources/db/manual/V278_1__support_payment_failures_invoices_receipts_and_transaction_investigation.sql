-- =============================================================================
-- Migration: V278_1__support_payment_failures_invoices_receipts_and_transaction_investigation.sql
-- Module 67: Payment Failures, Invoices, Receipts & Transaction Investigation
-- Phase 14: Billing & Subscription Support
-- =============================================================================

-- 1. Authoritative Payment Receipts Table
CREATE TABLE IF NOT EXISTS billing_payment_receipts (
    id BIGSERIAL PRIMARY KEY,
    receipt_number VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    invoice_id BIGINT,
    subscription_id BIGINT,
    customer_id BIGINT NOT NULL,
    customer_type VARCHAR(30) NOT NULL DEFAULT 'INDIVIDUAL',
    customer_name VARCHAR(150),
    customer_email VARCHAR(150),
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    payment_method_masked VARCHAR(64) DEFAULT '****-****-****-1234',
    payment_provider VARCHAR(50) DEFAULT 'RAZORPAY',
    provider_payment_id VARCHAR(100),
    status VARCHAR(30) NOT NULL DEFAULT 'ISSUED',
    storage_reference VARCHAR(500),
    issued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) DEFAULT 'SYSTEM',
    CONSTRAINT fk_bpr_transaction FOREIGN KEY (transaction_id) REFERENCES billing_payment_transactions(id) ON DELETE RESTRICT,
    CONSTRAINT fk_bpr_invoice FOREIGN KEY (invoice_id) REFERENCES billing_invoices(id) ON DELETE SET NULL,
    CONSTRAINT fk_bpr_subscription FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_bpr_receipt_number ON billing_payment_receipts(receipt_number);
CREATE INDEX IF NOT EXISTS idx_bpr_transaction_id ON billing_payment_receipts(transaction_id);
CREATE INDEX IF NOT EXISTS idx_bpr_invoice_id ON billing_payment_receipts(invoice_id);
CREATE INDEX IF NOT EXISTS idx_bpr_subscription_id ON billing_payment_receipts(subscription_id);
CREATE INDEX IF NOT EXISTS idx_bpr_customer_id ON billing_payment_receipts(customer_id);
CREATE INDEX IF NOT EXISTS idx_bpr_status ON billing_payment_receipts(status);
CREATE INDEX IF NOT EXISTS idx_bpr_issued_at ON billing_payment_receipts(issued_at);

-- 2. Transaction Investigations Table
CREATE TABLE IF NOT EXISTS support_transaction_investigations (
    id BIGSERIAL PRIMARY KEY,
    investigation_reference VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    case_id BIGINT,
    category VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    investigator_id VARCHAR(100),
    investigator_name VARCHAR(150),
    failure_classification VARCHAR(64),
    discrepancy_type VARCHAR(64) DEFAULT 'NONE',
    findings_summary TEXT,
    provider_status_snapshot VARCHAR(64),
    diagnostic_evidence_json TEXT,
    resolution_summary TEXT,
    resolution_outcome VARCHAR(64),
    escalation_department VARCHAR(64),
    resolved_at TIMESTAMP,
    resolved_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sti_transaction FOREIGN KEY (transaction_id) REFERENCES billing_payment_transactions(id) ON DELETE RESTRICT,
    CONSTRAINT fk_sti_case FOREIGN KEY (case_id) REFERENCES support_billing_cases(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_sti_reference ON support_transaction_investigations(investigation_reference);
CREATE INDEX IF NOT EXISTS idx_sti_transaction_id ON support_transaction_investigations(transaction_id);
CREATE INDEX IF NOT EXISTS idx_sti_case_id ON support_transaction_investigations(case_id);
CREATE INDEX IF NOT EXISTS idx_sti_status ON support_transaction_investigations(status);
CREATE INDEX IF NOT EXISTS idx_sti_category ON support_transaction_investigations(category);
CREATE INDEX IF NOT EXISTS idx_sti_discrepancy_type ON support_transaction_investigations(discrepancy_type);
CREATE INDEX IF NOT EXISTS idx_sti_investigator ON support_transaction_investigations(investigator_id);

-- 3. Confidential Investigation Notes Table
CREATE TABLE IF NOT EXISTS support_transaction_investigation_notes (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL,
    author_id VARCHAR(100) NOT NULL,
    author_name VARCHAR(150) NOT NULL,
    author_role VARCHAR(64) NOT NULL DEFAULT 'BILLING_SUPPORT_SPECIALIST',
    note_type VARCHAR(30) NOT NULL DEFAULT 'DIAGNOSTIC',
    content TEXT NOT NULL,
    is_confidential BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_stin_investigation FOREIGN KEY (investigation_id) REFERENCES support_transaction_investigations(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_stin_investigation_id ON support_transaction_investigation_notes(investigation_id);
CREATE INDEX IF NOT EXISTS idx_stin_created_at ON support_transaction_investigation_notes(created_at);

-- 4. Investigation Audit Events Table
CREATE TABLE IF NOT EXISTS support_transaction_investigation_events (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL,
    transaction_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    actor_id VARCHAR(100) NOT NULL,
    actor_name VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_stie_investigation FOREIGN KEY (investigation_id) REFERENCES support_transaction_investigations(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_stie_investigation_id ON support_transaction_investigation_events(investigation_id);
CREATE INDEX IF NOT EXISTS idx_stie_transaction_id ON support_transaction_investigation_events(transaction_id);
CREATE INDEX IF NOT EXISTS idx_stie_created_at ON support_transaction_investigation_events(created_at);

-- 5. Additional Supporting Indexes on Authoritative Billing Tables
CREATE INDEX IF NOT EXISTS idx_tx_customer_id ON billing_payment_transactions(customer_id);
CREATE INDEX IF NOT EXISTS idx_tx_created_at ON billing_payment_transactions(created_at);
CREATE INDEX IF NOT EXISTS idx_invoices_tx_id ON billing_invoices(transaction_id);
CREATE INDEX IF NOT EXISTS idx_invoices_customer_email ON billing_invoices(customer_email);

-- 6. Baseline Verification Seed Records
INSERT INTO billing_payment_receipts (
    id, receipt_number, transaction_id, invoice_id, subscription_id, customer_id, customer_type,
    customer_name, customer_email, amount, currency, payment_method_masked, payment_provider,
    provider_payment_id, status, storage_reference, issued_at, created_at, updated_at, created_by
) VALUES (
    1, 'RCPT-2026-0001', 1, 1, 1, 1, 'INDIVIDUAL',
    'Enterprise Demo Customer', 'billing-demo@hyrrapp.com', 99.00, 'USD', '****-****-****-4242', 'RAZORPAY',
    'pay_demo_success_001', 'ISSUED', 'receipts/2026/RCPT-2026-0001.pdf',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'SYSTEM'
) ON CONFLICT (receipt_number) DO NOTHING;

INSERT INTO support_transaction_investigations (
    id, investigation_reference, transaction_id, case_id, category, status, priority,
    investigator_id, investigator_name, failure_classification, discrepancy_type,
    findings_summary, provider_status_snapshot, diagnostic_evidence_json,
    resolution_summary, resolution_outcome, escalation_department,
    version, created_at, updated_at
) VALUES (
    1, 'TINV-2026-0001', 1, 1, 'PAYMENT_FAILURE_DIAGNOSIS', 'INVESTIGATING', 'HIGH',
    '101', 'Billing Specialist', 'PAYMENT_METHOD_REJECTED', 'NONE',
    'Customer reported card transaction was declined during plan renewal.', 'FAILED', '{"failure_code":"card_declined","error_stage":"authorization"}',
    NULL, NULL, NULL,
    0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
) ON CONFLICT (investigation_reference) DO NOTHING;

INSERT INTO support_transaction_investigation_notes (
    id, investigation_id, author_id, author_name, author_role, note_type, content, is_confidential, created_at
) VALUES (
    1, 1, '101', 'Billing Specialist', 'BILLING_SUPPORT_SPECIALIST', 'DIAGNOSTIC',
    'Checked payment provider gateway logs. Card authentication challenge failed with insufficient balance.', TRUE, CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_transaction_investigation_events (
    id, investigation_id, transaction_id, event_type, previous_status, new_status, actor_id, actor_name, description, metadata_json, created_at
) VALUES (
    1, 1, 1, 'INVESTIGATION_CREATED', NULL, 'OPEN', '101', 'Billing Specialist',
    'Transaction investigation opened for BCASE-2026-0001', '{"transaction_id": 1}', CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

-- Reset Sequences safely
SELECT setval('billing_payment_receipts_id_seq', COALESCE((SELECT MAX(id) FROM billing_payment_receipts), 1), true);
SELECT setval('support_transaction_investigations_id_seq', COALESCE((SELECT MAX(id) FROM support_transaction_investigations), 1), true);
SELECT setval('support_transaction_investigation_notes_id_seq', COALESCE((SELECT MAX(id) FROM support_transaction_investigation_notes), 1), true);
SELECT setval('support_transaction_investigation_events_id_seq', COALESCE((SELECT MAX(id) FROM support_transaction_investigation_events), 1), true);

