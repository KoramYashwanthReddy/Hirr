-- ==============================================================================
-- Migration: V295_35__enterprise_tenant_isolation_cross_company_security.sql
-- Module: 121 — Enterprise Tenant Isolation & Cross-Company Data Security Enforcement
-- Phase: 25 — Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance
-- System: HirrApp Ultimate Enterprise Support Platform
-- Description: Establishes enterprise tenant security policies, cross-company authorization
--              grants, immutable tenant security audit ledgers, and resource ownership rules.
-- ==============================================================================

-- 1. Tenant Security Policies Table
CREATE TABLE IF NOT EXISTS tenant_security_policies (
    policy_id VARCHAR(64) PRIMARY KEY,
    policy_name VARCHAR(128) NOT NULL,
    default_mode VARCHAR(32) NOT NULL DEFAULT 'FAIL_CLOSED',
    anti_idor_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    masking_status VARCHAR(32) NOT NULL DEFAULT 'NOT_FOUND_404',
    cross_company_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsp_mode ON tenant_security_policies(default_mode);

-- 2. Tenant Cross-Company Authorizations Table
CREATE TABLE IF NOT EXISTS tenant_cross_company_authorizations (
    auth_id VARCHAR(64) PRIMARY KEY,
    source_company_id BIGINT NOT NULL,
    target_company_id BIGINT NOT NULL,
    granted_user_id BIGINT NOT NULL,
    granted_user_email VARCHAR(128) NOT NULL,
    operation_scope VARCHAR(64) NOT NULL, -- SPECIALIST_SUPPORT, BILLING_AUDIT, ESCALATION_REVIEW, PARTNER_INTEGRATION
    purpose TEXT NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, EXPIRED, REVOKED
    authorized_by VARCHAR(64) NOT NULL,
    authorized_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    revoked_by VARCHAR(64),
    revoked_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_tcca_companies ON tenant_cross_company_authorizations(source_company_id, target_company_id);
CREATE INDEX IF NOT EXISTS idx_tcca_user ON tenant_cross_company_authorizations(granted_user_id);
CREATE INDEX IF NOT EXISTS idx_tcca_status ON tenant_cross_company_authorizations(status);

-- 3. Tenant Security Audit Ledger Table (Append-Only)
CREATE TABLE IF NOT EXISTS tenant_security_audit_ledger (
    audit_id VARCHAR(64) PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL, -- CROSS_TENANT_READ_BLOCKED, CROSS_TENANT_WRITE_BLOCKED, FORGED_TENANT_ID, MASS_ASSIGNMENT_BLOCKED, REVOKED_MEMBERSHIP_BLOCKED
    actor_id BIGINT,
    actor_email VARCHAR(128) NOT NULL,
    source_tenant_id BIGINT,
    target_tenant_id BIGINT NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(128) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'DENIED', -- DENIED, BLOCKED, GRANTED, AUTHORIZED
    details TEXT,
    event_digest_sha256 VARCHAR(128) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsal_target_tenant ON tenant_security_audit_ledger(target_tenant_id);
CREATE INDEX IF NOT EXISTS idx_tsal_actor ON tenant_security_audit_ledger(actor_email);
CREATE INDEX IF NOT EXISTS idx_tsal_created_at ON tenant_security_audit_ledger(created_at);

-- 4. Tenant Resource Ownership Rules Table
CREATE TABLE IF NOT EXISTS tenant_resource_ownership_rules (
    rule_id VARCHAR(64) PRIMARY KEY,
    resource_type VARCHAR(64) NOT NULL UNIQUE,
    ownership_column VARCHAR(64) NOT NULL,
    parent_resource_type VARCHAR(64),
    strict_hierarchical_check BOOLEAN NOT NULL DEFAULT TRUE,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tror_resource_type ON tenant_resource_ownership_rules(resource_type);

-- Initial Seed Records
INSERT INTO tenant_security_policies (policy_id, policy_name, default_mode, anti_idor_enabled, masking_status, cross_company_allowed, description)
VALUES
    ('POL-TEN-STRICT', 'Strict Company Isolation Policy', 'FAIL_CLOSED', true, 'NOT_FOUND_404', false, 'Default zero-trust tenant boundary rejecting cross-company access with 404 masking.'),
    ('POL-TEN-CROSS-AUTHORIZED', 'Audited Cross-Company Collaboration Policy', 'TIME_BOUNDED_GRANT', true, 'NOT_FOUND_404', true, 'Controlled cross-company access with dual-control authorization and immutable audit logging.')
ON CONFLICT (policy_id) DO NOTHING;

INSERT INTO tenant_resource_ownership_rules (rule_id, resource_type, ownership_column, parent_resource_type, strict_hierarchical_check, description)
VALUES
    ('RULE-OWN-01', 'SUPPORT_TICKET', 'company_id', NULL, true, 'Support tickets directly belong to company.'),
    ('RULE-OWN-02', 'TICKET_MESSAGE', 'company_id', 'SUPPORT_TICKET', true, 'Ticket messages inherit company from parent ticket.'),
    ('RULE-OWN-03', 'ATTACHMENT', 'company_id', 'SUPPORT_TICKET', true, 'Attachments validate against parent ticket company.'),
    ('RULE-OWN-04', 'BILLING_CASE', 'company_id', NULL, true, 'Billing support cases belong to company.'),
    ('RULE-OWN-05', 'COMPANY_REPORT', 'company_id', NULL, true, 'Company operational reports and analytics.')
ON CONFLICT (rule_id) DO NOTHING;

