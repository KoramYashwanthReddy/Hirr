-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V238.1
-- DOMAIN: TICKET_CATEGORIES_SUBCATEGORIES_TAGS_AND_CUSTOM_FIELDS
-- MODULE: 22 - Ticket Categories, Subcategories, Tags & Configurable Custom Fields
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT TICKET CATEGORIES TABLE
CREATE TABLE IF NOT EXISTS support_ticket_categories (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    applicable_scope VARCHAR(32) NOT NULL DEFAULT 'ALL',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stc_code ON support_ticket_categories (code);
CREATE INDEX IF NOT EXISTS idx_stc_active ON support_ticket_categories (is_active);
CREATE INDEX IF NOT EXISTS idx_stc_display_order ON support_ticket_categories (display_order ASC);

-- 2. SUPPORT TICKET SUBCATEGORIES TABLE
CREATE TABLE IF NOT EXISTS support_ticket_subcategories (
    id BIGSERIAL PRIMARY KEY,
    category_id BIGINT NOT NULL REFERENCES support_ticket_categories(id) ON DELETE CASCADE,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stsc_code ON support_ticket_subcategories (code);
CREATE INDEX IF NOT EXISTS idx_stsc_category ON support_ticket_subcategories (category_id);
CREATE INDEX IF NOT EXISTS idx_stsc_active ON support_ticket_subcategories (is_active);
CREATE INDEX IF NOT EXISTS idx_stsc_display_order ON support_ticket_subcategories (display_order ASC);

-- 3. SUPPORT TICKET TAGS TABLE
CREATE TABLE IF NOT EXISTS support_ticket_tags (
    id BIGSERIAL PRIMARY KEY,
    tag_key VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    usage_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stt_tag_key ON support_ticket_tags (tag_key);
CREATE INDEX IF NOT EXISTS idx_stt_active ON support_ticket_tags (is_active);

-- 4. SUPPORT TICKET TAG ASSOCIATIONS TABLE
CREATE TABLE IF NOT EXISTS support_ticket_tag_associations (
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    tag_id BIGINT NOT NULL REFERENCES support_ticket_tags(id) ON DELETE CASCADE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (ticket_id, tag_id)
);

CREATE INDEX IF NOT EXISTS idx_stta_tag_id ON support_ticket_tag_associations (tag_id);

-- 5. SUPPORT CUSTOM FIELD DEFINITIONS TABLE
CREATE TABLE IF NOT EXISTS support_custom_field_definitions (
    id BIGSERIAL PRIMARY KEY,
    field_key VARCHAR(64) NOT NULL UNIQUE,
    label VARCHAR(128) NOT NULL,
    help_text VARCHAR(255),
    field_type VARCHAR(32) NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    category_id BIGINT REFERENCES support_ticket_categories(id) ON DELETE SET NULL,
    subcategory_id BIGINT REFERENCES support_ticket_subcategories(id) ON DELETE SET NULL,
    audience VARCHAR(32) NOT NULL DEFAULT 'ALL',
    options_json TEXT,
    min_length INT,
    max_length INT,
    min_value DOUBLE PRECISION,
    max_value DOUBLE PRECISION,
    default_value VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_scfd_field_key ON support_custom_field_definitions (field_key);
CREATE INDEX IF NOT EXISTS idx_scfd_category ON support_custom_field_definitions (category_id);
CREATE INDEX IF NOT EXISTS idx_scfd_subcategory ON support_custom_field_definitions (subcategory_id);
CREATE INDEX IF NOT EXISTS idx_scfd_active ON support_custom_field_definitions (is_active);

-- 6. SUPPORT TICKET CUSTOM FIELD VALUES TABLE
CREATE TABLE IF NOT EXISTS support_ticket_custom_field_values (
    id BIGSERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    field_id BIGINT NOT NULL REFERENCES support_custom_field_definitions(id) ON DELETE CASCADE,
    field_key VARCHAR(64) NOT NULL,
    field_type VARCHAR(32) NOT NULL,
    value_text TEXT,
    value_number DOUBLE PRECISION,
    value_boolean BOOLEAN,
    value_date DATE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ticket_field UNIQUE (ticket_id, field_id)
);

CREATE INDEX IF NOT EXISTS idx_stcfv_ticket ON support_ticket_custom_field_values (ticket_id);
CREATE INDEX IF NOT EXISTS idx_stcfv_field ON support_ticket_custom_field_values (field_id);

-- 7. ALTER SUPPORT TICKETS TABLE FOR CLASSIFICATION ASSOCIATIONS
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_id BIGINT REFERENCES support_ticket_categories(id) ON DELETE SET NULL;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_id BIGINT REFERENCES support_ticket_subcategories(id) ON DELETE SET NULL;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_name VARCHAR(128);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_name VARCHAR(128);

CREATE INDEX IF NOT EXISTS idx_st_category ON support_tickets (category_id);
CREATE INDEX IF NOT EXISTS idx_st_subcategory ON support_tickets (subcategory_id);

-- 8. SEED BASELINE CATEGORIES
INSERT INTO support_ticket_categories (id, code, name, description, is_active, display_order, applicable_scope)
VALUES
    (1, 'ACCOUNT_PROFILE', 'Account & Profile', 'User profile, contact details, account settings', TRUE, 1, 'ALL'),
    (2, 'LOGIN_AUTH', 'Login & Authentication', 'SSO, passwords, 2FA challenges, session issues', TRUE, 2, 'ALL'),
    (3, 'COMPANY_MGMT', 'Company Management', 'Company verification, team member roles, organization settings', TRUE, 3, 'ALL'),
    (4, 'JOB_POSTING', 'Job Posting & Management', 'Requisitions, job status, candidate matching', TRUE, 4, 'ALL'),
    (5, 'RECRUITMENT', 'Recruitment & Applications', 'Applications, interviews, candidate communications', TRUE, 5, 'ALL'),
    (6, 'PAYMENTS_SUBSCRIPTIONS', 'Payments & Subscriptions', 'Billing invoices, subscription tiers, payment failures', TRUE, 6, 'ALL'),
    (7, 'TECHNICAL_ISSUES', 'Technical Issues', 'Webhooks, API keys, system errors, integrations', TRUE, 7, 'ALL'),
    (8, 'TRUST_SAFETY', 'Trust & Safety', 'Compliance, GDPR data export, abuse reporting', TRUE, 8, 'ALL')
ON CONFLICT (code) DO NOTHING;

-- 9. SEED BASELINE SUBCATEGORIES
INSERT INTO support_ticket_subcategories (id, category_id, code, name, description, is_active, display_order)
VALUES
    (1, 1, 'PROFILE_UPDATES', 'Profile Updates', 'Modifying candidate or recruiter profile fields', TRUE, 1),
    (2, 1, 'EMAIL_VERIFICATION', 'Email Verification', 'Email change or verification link issues', TRUE, 2),
    (3, 2, 'LOGIN_PROBLEMS', 'Login Problems', 'Inability to sign in or password locked', TRUE, 1),
    (4, 2, 'PASSWORD_RESET', 'Password Reset', 'Password recovery and magic link issues', TRUE, 2),
    (5, 2, '2FA_DEVICE_TRUST', '2FA & Device Trust', 'Two-factor authentication and device recognition', TRUE, 3),
    (6, 3, 'VERIFICATION_STATUS', 'Verification Status', 'Company identity verification inquiries', TRUE, 1),
    (7, 3, 'SIGNATORY_TRANSFER', 'Signatory Transfer', 'Transferring company signatory or admin rights', TRUE, 2),
    (8, 4, 'REQUISITION_APPROVAL', 'Requisition Approval', 'Hiring manager requisition workflow issues', TRUE, 1),
    (9, 4, 'JOB_VISIBILITY', 'Job Visibility', 'Job posting syndication or search indexing', TRUE, 2),
    (10, 5, 'APPLICATION_PIPELINE', 'Application Pipeline', 'Candidate stage progression issues', TRUE, 1),
    (11, 5, 'INTERVIEW_SCHEDULE', 'Interview Scheduling', 'Calendar sync and interviewer availability', TRUE, 2),
    (12, 6, 'PAYMENT_FAILURE', 'Payment Failure', 'Credit card or automated debit payment failures', TRUE, 1),
    (13, 6, 'INVOICE_REQUEST', 'Invoice Request', 'Past invoice generation and tax receipt requests', TRUE, 2),
    (14, 6, 'SUBSCRIPTION_UPGRADE', 'Subscription Upgrade', 'Tier changes and seat additions', TRUE, 3),
    (15, 7, 'WEBHOOK_TIMEOUT', 'Webhook Timeout', 'Inbound/outbound webhook delivery latency', TRUE, 1),
    (16, 7, 'API_RATE_LIMIT', 'API Rate Limit', '429 rate limit quota increases for integrations', TRUE, 2),
    (17, 8, 'GDPR_EXPORT', 'GDPR Export', 'Candidate unredacted data export compliance', TRUE, 1),
    (18, 8, 'DISPUTE_INVESTIGATION', 'Dispute Investigation', 'Referral dispute and fraud reporting', TRUE, 2)
ON CONFLICT (code) DO NOTHING;

-- 10. SEED BASELINE TAGS
INSERT INTO support_ticket_tags (id, tag_key, name, description, is_active, scope)
VALUES
    (1, 'login-issue', 'Login Issue', 'Authentication and login failure problems', TRUE, 'GLOBAL'),
    (2, 'payment-failure', 'Payment Failure', 'Failed payment transaction or invoice processing', TRUE, 'GLOBAL'),
    (3, 'billing-dispute', 'Billing Dispute', 'Signatory or invoice billing disputes', TRUE, 'GLOBAL'),
    (4, 'technical-error', 'Technical Error', 'Internal 500 error or gateway timeout', TRUE, 'GLOBAL'),
    (5, 'company-verification', 'Company Verification', 'Corporate identity and trust center validation', TRUE, 'GLOBAL'),
    (6, 'gdpr-compliance', 'GDPR Compliance', 'Regulatory privacy and compliance requests', TRUE, 'GLOBAL')
ON CONFLICT (tag_key) DO NOTHING;

-- 11. SEED BASELINE CUSTOM FIELD DEFINITIONS
INSERT INTO support_custom_field_definitions (id, field_key, label, help_text, field_type, is_required, is_active, display_order, category_id, subcategory_id, audience, options_json, min_length, max_length, min_value, max_value, default_value, version)
VALUES
    (1, 'error_code', 'Error Code', 'HTTP or system error code e.g. 504 Gateway Timeout', 'TEXT', FALSE, TRUE, 1, 7, NULL, 'ALL', NULL, 1, 64, NULL, NULL, NULL, 1),
    (2, 'invoice_number', 'Invoice Number', 'Applicable billing invoice identifier e.g. INV-2026-001', 'TEXT', FALSE, TRUE, 1, 6, NULL, 'ALL', NULL, 3, 64, NULL, NULL, NULL, 1),
    (3, 'affected_amount', 'Disputed Amount (USD)', 'Total monetary amount in question', 'NUMBER', FALSE, TRUE, 2, 6, NULL, 'ALL', NULL, NULL, NULL, 0.0, 1000000.0, NULL, 1),
    (4, 'is_urgent_billing', 'Immediate Service Risk', 'Risk of account suspension or service disruption', 'BOOLEAN', FALSE, TRUE, 3, 6, NULL, 'ALL', NULL, NULL, NULL, NULL, NULL, 'false', 1),
    (5, 'incident_date', 'Incident First Observed', 'Date issue was first encountered (YYYY-MM-DD)', 'DATE', FALSE, TRUE, 2, 7, NULL, 'ALL', NULL, NULL, NULL, NULL, NULL, NULL, 1),
    (6, 'deployment_env', 'Affected Environment', 'Target HirrApp environment', 'SINGLE_SELECT', FALSE, TRUE, 0, NULL, NULL, 'ALL', '[{"id":"PROD","label":"Production"},{"id":"STAGING","label":"Staging"},{"id":"DEV","label":"Development"}]', NULL, NULL, NULL, NULL, 'PROD', 1)
ON CONFLICT (field_key) DO NOTHING;

