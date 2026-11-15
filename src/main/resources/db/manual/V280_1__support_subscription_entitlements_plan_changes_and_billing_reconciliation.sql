-- =========================================================================
-- Migration: V280_1__support_subscription_entitlements_plan_changes_and_billing_reconciliation.sql
-- Module 69: Subscription Entitlements, Plan Changes & Billing Reconciliation
-- System: Ultimate Enterprise Support System
-- Phase 14: Billing & Subscription Support
-- =========================================================================

-- 1. Support Plan Change Requests Table
CREATE TABLE IF NOT EXISTS support_plan_change_requests (
    id BIGSERIAL PRIMARY KEY,
    request_reference VARCHAR(100) NOT NULL UNIQUE,
    subscription_id BIGINT NOT NULL,
    billing_case_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    current_plan_id BIGINT NOT NULL,
    current_plan_name VARCHAR(150),
    target_plan_id BIGINT NOT NULL,
    target_plan_name VARCHAR(150),
    change_type VARCHAR(40) NOT NULL,
    change_timing VARCHAR(40) NOT NULL DEFAULT 'IMMEDIATE',
    status VARCHAR(40) NOT NULL DEFAULT 'REQUESTED',
    requested_effective_date TIMESTAMP,
    proration_amount NUMERIC(12, 2) DEFAULT 0.00,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    customer_reason TEXT,
    support_notes TEXT,
    rejection_reason TEXT,
    cancellation_reason TEXT,
    requested_by_id VARCHAR(100) NOT NULL,
    requested_by_name VARCHAR(150),
    approved_by_id VARCHAR(100),
    approved_by_name VARCHAR(150),
    approved_at TIMESTAMP,
    applied_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_spcr_reference ON support_plan_change_requests(request_reference);
CREATE INDEX IF NOT EXISTS idx_spcr_subscription_id ON support_plan_change_requests(subscription_id);
CREATE INDEX IF NOT EXISTS idx_spcr_company_id ON support_plan_change_requests(company_id);
CREATE INDEX IF NOT EXISTS idx_spcr_billing_case_id ON support_plan_change_requests(billing_case_id);
CREATE INDEX IF NOT EXISTS idx_spcr_status ON support_plan_change_requests(status);
CREATE INDEX IF NOT EXISTS idx_spcr_created_at ON support_plan_change_requests(created_at);

-- 2. Support Subscription Reconciliations Table
CREATE TABLE IF NOT EXISTS support_subscription_reconciliations (
    id BIGSERIAL PRIMARY KEY,
    reconciliation_reference VARCHAR(100) NOT NULL UNIQUE,
    subscription_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    billing_case_id BIGINT,
    reconciliation_mode VARCHAR(40) NOT NULL DEFAULT 'INSPECTION',
    scope VARCHAR(40) NOT NULL DEFAULT 'SUBSCRIPTION',
    status VARCHAR(40) NOT NULL DEFAULT 'COMPLETED',
    records_inspected INT NOT NULL DEFAULT 1,
    discrepancies_detected INT NOT NULL DEFAULT 0,
    discrepancies_resolved INT NOT NULL DEFAULT 0,
    summary TEXT,
    executed_by_id VARCHAR(100) NOT NULL,
    executed_by_name VARCHAR(150),
    started_at TIMESTAMP NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ssr_reference ON support_subscription_reconciliations(reconciliation_reference);
CREATE INDEX IF NOT EXISTS idx_ssr_subscription_id ON support_subscription_reconciliations(subscription_id);
CREATE INDEX IF NOT EXISTS idx_ssr_company_id ON support_subscription_reconciliations(company_id);
CREATE INDEX IF NOT EXISTS idx_ssr_status ON support_subscription_reconciliations(status);
CREATE INDEX IF NOT EXISTS idx_ssr_created_at ON support_subscription_reconciliations(created_at);

-- 3. Support Subscription Discrepancies Table
CREATE TABLE IF NOT EXISTS support_subscription_discrepancies (
    id BIGSERIAL PRIMARY KEY,
    discrepancy_reference VARCHAR(100) NOT NULL UNIQUE,
    reconciliation_id BIGINT REFERENCES support_subscription_reconciliations(id) ON DELETE CASCADE,
    subscription_id BIGINT NOT NULL,
    company_id BIGINT,
    transaction_id BIGINT,
    billing_case_id BIGINT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'DETECTED',
    expected_state TEXT NOT NULL,
    observed_state TEXT NOT NULL,
    recommended_action TEXT,
    remediation_action VARCHAR(64),
    remediation_outcome TEXT,
    resolved_by VARCHAR(150),
    resolved_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ssd_reference ON support_subscription_discrepancies(discrepancy_reference);
CREATE INDEX IF NOT EXISTS idx_ssd_reconciliation_id ON support_subscription_discrepancies(reconciliation_id);
CREATE INDEX IF NOT EXISTS idx_ssd_subscription_id ON support_subscription_discrepancies(subscription_id);
CREATE INDEX IF NOT EXISTS idx_ssd_category ON support_subscription_discrepancies(category);
CREATE INDEX IF NOT EXISTS idx_ssd_status ON support_subscription_discrepancies(status);

-- 4. Support Subscription Audit Events Table
CREATE TABLE IF NOT EXISTS support_subscription_audit_events (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT,
    plan_change_request_id BIGINT,
    reconciliation_id BIGINT,
    discrepancy_id BIGINT,
    event_type VARCHAR(64) NOT NULL,
    from_status VARCHAR(40),
    to_status VARCHAR(40),
    actor_id VARCHAR(100) NOT NULL,
    actor_name VARCHAR(150) NOT NULL,
    action_summary TEXT NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ssae_subscription_id ON support_subscription_audit_events(subscription_id);
CREATE INDEX IF NOT EXISTS idx_ssae_pcr_id ON support_subscription_audit_events(plan_change_request_id);
CREATE INDEX IF NOT EXISTS idx_ssae_rec_id ON support_subscription_audit_events(reconciliation_id);
CREATE INDEX IF NOT EXISTS idx_ssae_created_at ON support_subscription_audit_events(created_at);

-- =========================================================================
-- Baseline Seed Data
-- =========================================================================

-- Baseline Plan Change Request
INSERT INTO support_plan_change_requests (
    id, request_reference, subscription_id, billing_case_id, company_id,
    current_plan_id, current_plan_name, target_plan_id, target_plan_name,
    change_type, change_timing, status, requested_effective_date, proration_amount, currency,
    customer_reason, support_notes, requested_by_id, requested_by_name,
    created_at, updated_at
) VALUES (
    1, 'SPCR-2026-0001', 1, 1, 10,
    1, 'Starter Monthly', 2, 'Professional Monthly',
    'UPGRADE', 'IMMEDIATE', 'AWAITING_APPROVAL', NOW(), 49.99, 'USD',
    'Customer requested upgrade to Professional plan for advanced search and job posting quota.',
    'Verified payment history. Proration computed via billing engine.',
    '101', 'Support Lead',
    NOW(), NOW()
) ON CONFLICT (id) DO NOTHING;

-- Baseline Reconciliation Run
INSERT INTO support_subscription_reconciliations (
    id, reconciliation_reference, subscription_id, company_id, billing_case_id,
    reconciliation_mode, scope, status, records_inspected, discrepancies_detected, discrepancies_resolved,
    summary, executed_by_id, executed_by_name, started_at, completed_at, created_at
) VALUES (
    1, 'SREC-2026-0001', 1, 10, 1,
    'INSPECTION', 'SUBSCRIPTION', 'COMPLETED', 1, 1, 0,
    'Targeted inspection identified entitlement mismatch between active subscription status and feature quota cache.',
    '101', 'Support Lead', NOW(), NOW(), NOW()
) ON CONFLICT (id) DO NOTHING;

-- Baseline Discrepancy
INSERT INTO support_subscription_discrepancies (
    id, discrepancy_reference, reconciliation_id, subscription_id, company_id, billing_case_id,
    category, severity, status, expected_state, observed_state, recommended_action,
    created_at, updated_at
) VALUES (
    1, 'SDISC-2026-0001', 1, 1, 10, 1,
    'ENTITLEMENT_MISMATCH', 'MEDIUM', 'DETECTED',
    'ACTIVE subscription should have ADVANCED_SEARCH quota provisioned.',
    'Quota counter missing in active entitlement registry.',
    'Execute entitlement recalculation and cache refresh.',
    NOW(), NOW()
) ON CONFLICT (id) DO NOTHING;

-- Baseline Audit Event
INSERT INTO support_subscription_audit_events (
    id, subscription_id, plan_change_request_id, reconciliation_id, discrepancy_id,
    event_type, from_status, to_status, actor_id, actor_name, action_summary, metadata_json, created_at
) VALUES (
    1, 1, 1, 1, 1,
    'RECONCILIATION_COMPLETED', NULL, 'COMPLETED',
    '101', 'Support Lead', 'Inspection run SREC-2026-0001 detected 1 entitlement mismatch discrepancy.',
    '{"discrepancyRef":"SDISC-2026-0001"}', NOW()
) ON CONFLICT (id) DO NOTHING;

-- Reset sequences
SELECT setval('support_plan_change_requests_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_plan_change_requests));
SELECT setval('support_subscription_reconciliations_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_subscription_reconciliations));
SELECT setval('support_subscription_discrepancies_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_subscription_discrepancies));
SELECT setval('support_subscription_audit_events_id_seq', (SELECT COALESCE(MAX(id), 1) FROM support_subscription_audit_events));
