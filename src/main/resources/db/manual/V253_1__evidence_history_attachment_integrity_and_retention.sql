-- =============================================================================
-- Migration V253_1: Evidence History, Attachment Integrity & Secure Retention Policies
-- Module 40 of 120 (Phase 8: Conversation & Attachment Services)
-- =============================================================================

-- 1. Alter support_attachments table with integrity and retention tracking columns
ALTER TABLE support_attachments
    ADD COLUMN IF NOT EXISTS content_version INT NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS integrity_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    ADD COLUMN IF NOT EXISTS integrity_verified_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS observed_checksum VARCHAR(64),
    ADD COLUMN IF NOT EXISTS retention_policy_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS retention_deadline TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS retention_hold BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS retention_hold_reason VARCHAR(255),
    ADD COLUMN IF NOT EXISTS retention_hold_by_user_id BIGINT,
    ADD COLUMN IF NOT EXISTS retention_hold_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_sa_integrity_status ON support_attachments(integrity_status);
CREATE INDEX IF NOT EXISTS idx_sa_retention_deadline ON support_attachments(retention_deadline);
CREATE INDEX IF NOT EXISTS idx_sa_retention_hold ON support_attachments(retention_hold);

-- 2. Create support_retention_policies table
CREATE TABLE IF NOT EXISTS support_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(255),
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL', -- 'GLOBAL', 'COMPANY', 'CATEGORY'
    company_id VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    category VARCHAR(64),
    retention_days INT NOT NULL DEFAULT 365,
    calculation_basis VARCHAR(32) NOT NULL DEFAULT 'CREATION_TIME', -- 'CREATION_TIME', 'RELEASE_TIME'
    expiry_action VARCHAR(32) NOT NULL DEFAULT 'SOFT_DELETE', -- 'SOFT_DELETE', 'PERMANENT_DELETE'
    allow_hold_override BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- 'ACTIVE', 'INACTIVE'
    version INT NOT NULL DEFAULT 1,
    effective_from TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_srp_scope ON support_retention_policies(scope);
CREATE INDEX IF NOT EXISTS idx_srp_company_id ON support_retention_policies(company_id);
CREATE INDEX IF NOT EXISTS idx_srp_status ON support_retention_policies(status);

-- 3. Create support_attachment_evidence table (Append-Only Evidence Audit Ledger)
CREATE TABLE IF NOT EXISTS support_attachment_evidence (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(64) NOT NULL UNIQUE,
    attachment_id VARCHAR(64) NOT NULL,
    ticket_reference VARCHAR(32) NOT NULL,
    content_version INT NOT NULL DEFAULT 1,
    event_type VARCHAR(64) NOT NULL,
    event_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actor_type VARCHAR(32) NOT NULL, -- 'USER', 'AGENT', 'ADMIN', 'SYSTEM', 'SCHEDULER'
    actor_user_id BIGINT,
    actor_email VARCHAR(255),
    actor_name VARCHAR(150),
    actor_role VARCHAR(100),
    correlation_id VARCHAR(64),
    reason_code VARCHAR(128),
    expected_checksum VARCHAR(64),
    observed_checksum VARCHAR(64),
    retention_policy_id VARCHAR(64),
    retention_deadline TIMESTAMP WITH TIME ZONE,
    outcome VARCHAR(32) NOT NULL, -- 'SUCCESS', 'FAILURE', 'WARNING', 'BLOCKED'
    details VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sae_attachment_id ON support_attachment_evidence(attachment_id, event_timestamp);
CREATE INDEX IF NOT EXISTS idx_sae_ticket_ref ON support_attachment_evidence(ticket_reference, event_timestamp);
CREATE INDEX IF NOT EXISTS idx_sae_event_type ON support_attachment_evidence(event_type);

-- 4. Seed Canonical Retention Policies
INSERT INTO support_retention_policies (
    policy_id, name, description, scope, company_id, category, retention_days, calculation_basis, expiry_action, allow_hold_override, status, version
) VALUES
(
    'POL-DEFAULT-GLOBAL',
    'Standard 1-Year Global Retention Policy',
    'Default enterprise retention policy retaining customer attachments for 365 days after creation',
    'GLOBAL',
    'GLOBAL',
    NULL,
    365,
    'CREATION_TIME',
    'SOFT_DELETE',
    TRUE,
    'ACTIVE',
    1
),
(
    'POL-DIAGNOSTIC-LOGS',
    '30-Day Diagnostic Logs & System Dumps Policy',
    'Short-lived policy for temporary debugging logs, heap dumps, and diagnostic trace files',
    'CATEGORY',
    'GLOBAL',
    'LOGS',
    30,
    'CREATION_TIME',
    'PERMANENT_DELETE',
    TRUE,
    'ACTIVE',
    1
),
(
    'POL-FINANCIAL-RECORDS',
    '7-Year Billing & Invoicing Proof Retention',
    'Compliance-mandated retention for invoices, receipts, and proof of payment documentation',
    'CATEGORY',
    'GLOBAL',
    'BILLING',
    2555,
    'CREATION_TIME',
    'SOFT_DELETE',
    TRUE,
    'ACTIVE',
    1
),
(
    'POL-ACME-ENTERPRISE',
    'Acme Corp 2-Year Enterprise Retention',
    'Tenant-specific retention agreement for Acme Corporation tickets and case evidence',
    'COMPANY',
    'COMP-ACME',
    NULL,
    730,
    'CREATION_TIME',
    'SOFT_DELETE',
    TRUE,
    'ACTIVE',
    1
)
ON CONFLICT (policy_id) DO NOTHING;
