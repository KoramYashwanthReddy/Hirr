-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V236.1
-- DOMAIN: COMPANY_TENANT_ISOLATION_AND_SECURITY_BOUNDARIES
-- MODULE: 20 - Company Tenant Isolation, Cross-Service Authorization & Security Boundary Verification
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. TENANT SECURITY POLICIES TABLE
CREATE TABLE IF NOT EXISTS tenant_security_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    domain VARCHAR(64) NOT NULL DEFAULT 'SUPPORT',
    enforcement_mode VARCHAR(32) NOT NULL DEFAULT 'STRICT_ENFORCE',
    description TEXT NOT NULL,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_tsp_policy_id ON tenant_security_policies (policy_id);
CREATE INDEX IF NOT EXISTS idx_tsp_domain ON tenant_security_policies (domain);
CREATE INDEX IF NOT EXISTS idx_tsp_mode ON tenant_security_policies (enforcement_mode);

-- 2. CROSS-SERVICE AUTHORIZATION CONTRACTS TABLE
CREATE TABLE IF NOT EXISTS cross_service_authorization_contracts (
    id BIGSERIAL PRIMARY KEY,
    contract_id VARCHAR(64) NOT NULL UNIQUE,
    caller_service VARCHAR(64) NOT NULL,
    target_service VARCHAR(64) NOT NULL,
    allowed_operations VARCHAR(256) NOT NULL,
    required_tenant_scope VARCHAR(32) NOT NULL DEFAULT 'COMPANY',
    signature_verification_required BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_csac_contract_id ON cross_service_authorization_contracts (contract_id);
CREATE INDEX IF NOT EXISTS idx_csac_caller ON cross_service_authorization_contracts (caller_service);
CREATE INDEX IF NOT EXISTS idx_csac_target ON cross_service_authorization_contracts (target_service);

-- 3. TENANT SECURITY BOUNDARY AUDIT LOG TABLE
CREATE TABLE IF NOT EXISTS tenant_security_boundary_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(128) NOT NULL,
    caller_service VARCHAR(64) NOT NULL DEFAULT 'WEB_GATEWAY',
    target_tenant_id VARCHAR(64) NOT NULL,
    attempted_tenant_id VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(64) NOT NULL,
    operation VARCHAR(64) NOT NULL,
    result VARCHAR(32) NOT NULL,
    violation_reason VARCHAR(128),
    client_ip VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_tsba_audit_id ON tenant_security_boundary_audits (audit_id);
CREATE INDEX IF NOT EXISTS idx_tsba_actor ON tenant_security_boundary_audits (actor_user_id);
CREATE INDEX IF NOT EXISTS idx_tsba_target_tenant ON tenant_security_boundary_audits (target_tenant_id);
CREATE INDEX IF NOT EXISTS idx_tsba_result ON tenant_security_boundary_audits (result);
CREATE INDEX IF NOT EXISTS idx_tsba_timestamp ON tenant_security_boundary_audits (timestamp DESC);

-- 4. SEED CANONICAL TENANT SECURITY POLICIES
INSERT INTO tenant_security_policies (policy_id, name, domain, enforcement_mode, description, is_enabled)
VALUES
    ('POL-TEN-ISOLATION-STRICT', 'Strict Company Tenant Isolation', 'SUPPORT', 'STRICT_ENFORCE', 'Enforces zero cross-company resource visibility and data access across all support entities.', TRUE),
    ('POL-TEN-ANTI-IDOR', 'Anti-IDOR Ownership Verification', 'DATA_ACCESS', 'STRICT_ENFORCE', 'Validates complete server-side resource-to-company ownership mapping before returning or mutating records.', TRUE),
    ('POL-TEN-CROSS-SERVICE-CONTRACT', 'Internal Module Boundary Contracts', 'SERVICE_MESH', 'STRICT_ENFORCE', 'Requires trusted internal service identity and propagated tenant context for all inter-module calls.', TRUE),
    ('POL-TEN-CACHE-NAMESPACING', 'Tenant-Scoped Cache Key Namespacing', 'CACHING', 'STRICT_ENFORCE', 'Enforces strict tenant prefixes (support:tenant:{id}:...) on all distributed and local cache entries.', TRUE),
    ('POL-TEN-ADMIN-OVERRIDE-GOVERNANCE', 'Audited Platform Admin Override', 'GOVERNANCE', 'AUDITED_EXCEPTION', 'Restricts cross-tenant administrative inspection to explicit policies with non-repudiation logging.', TRUE)
ON CONFLICT (policy_id) DO NOTHING;

-- 5. SEED CANONICAL CROSS-SERVICE AUTHORIZATION CONTRACTS
INSERT INTO cross_service_authorization_contracts (contract_id, caller_service, target_service, allowed_operations, required_tenant_scope, signature_verification_required, status)
VALUES
    ('CSC-SUPPORT-TO-COMPANY', 'SUPPORT_SERVICE', 'COMPANY_IDENTITY_SERVICE', 'company.membership.verify,company.profile.read', 'COMPANY', TRUE, 'ACTIVE'),
    ('CSC-SUPPORT-TO-BILLING', 'SUPPORT_SERVICE', 'BILLING_REFUND_SERVICE', 'billing.ledger.read,billing.refund.initiate', 'COMPANY', TRUE, 'ACTIVE'),
    ('CSC-SUPPORT-TO-CANDIDATE', 'SUPPORT_SERVICE', 'CANDIDATE_DATA_SERVICE', 'candidate.privacy.export,candidate.profile.read', 'COMPANY', TRUE, 'ACTIVE'),
    ('CSC-SUPPORT-TO-AUTH', 'SUPPORT_SERVICE', 'AUTH_CREDENTIAL_SERVICE', 'auth.session.purge,auth.mfa.reset', 'GLOBAL', TRUE, 'ACTIVE')
ON CONFLICT (contract_id) DO NOTHING;

-- 6. SEED BASELINE BOUNDARY AUDIT ENTRIES
INSERT INTO tenant_security_boundary_audits (audit_id, actor_user_id, actor_email, caller_service, target_tenant_id, attempted_tenant_id, resource_type, resource_id, operation, result, violation_reason, client_ip)
VALUES
    ('AUD-TBD-001', 4, 'agent.triage@hyrrapp.com', 'WEB_GATEWAY', 'COMP-ACME-CORP', 'COMP-BETA-INC', 'SUPPORT_TEAM', 'STM-ENTERPRISE-BETA', 'team.read', 'DENIED', 'CROSS_TENANT_IDOR_BLOCKED', '192.168.1.15'),
    ('AUD-TBD-002', 2, 'lead.support@hyrrapp.com', 'SUPPORT_SERVICE', 'COMP-ACME-CORP', 'COMP-ACME-CORP', 'CUSTOMER_CHALLENGE', 'CHL-BOOT-102', 'challenge.read', 'ALLOWED', NULL, '192.168.1.10')
ON CONFLICT (audit_id) DO NOTHING;

