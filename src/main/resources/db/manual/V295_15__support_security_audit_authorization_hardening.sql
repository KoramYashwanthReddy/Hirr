-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V295.15
-- DOMAIN: SUPPORT_SECURITY_AUDIT_AUTHORIZATION_HARDENING
-- MODULE: 101 - End-to-End Support Security Audit & Authorization Hardening
-- PHASE: 21 - Security, Privacy & Compliance (First Module of Phase 21)
-- AUTHOR: HirrApp Enterprise Application Security Team
-- ==============================================================================

-- 1. SUPPORT SECURITY AUDIT EVENTS TABLE
CREATE TABLE IF NOT EXISTS support_security_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL, -- AUTHORIZATION_DENIED, CROSS_TENANT_ACCESS_BLOCKED, IDOR_PROBE_DETECTED, etc.
    severity VARCHAR(16) NOT NULL DEFAULT 'MEDIUM', -- CRITICAL, HIGH, MEDIUM, LOW, INFO
    actor_id BIGINT,
    actor_email VARCHAR(128),
    actor_role VARCHAR(64),
    target_resource VARCHAR(128),
    resource_id VARCHAR(128),
    company_scope VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    attempted_scope VARCHAR(64),
    client_ip VARCHAR(64),
    user_agent VARCHAR(256),
    status VARCHAR(32) NOT NULL DEFAULT 'BLOCKED', -- BLOCKED, PERMITTED, AUDITED, REMEDIATED
    remediation_action VARCHAR(256),
    details_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ssae_event_id ON support_security_audit_events (event_id);
CREATE INDEX IF NOT EXISTS idx_ssae_event_type ON support_security_audit_events (event_type);
CREATE INDEX IF NOT EXISTS idx_ssae_severity ON support_security_audit_events (severity);
CREATE INDEX IF NOT EXISTS idx_ssae_actor_id ON support_security_audit_events (actor_id);
CREATE INDEX IF NOT EXISTS idx_ssae_company_scope ON support_security_audit_events (company_scope);
CREATE INDEX IF NOT EXISTS idx_ssae_created_at ON support_security_audit_events (created_at DESC);

-- 2. SUPPORT SECURITY FINDINGS TABLE
CREATE TABLE IF NOT EXISTS support_security_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_id VARCHAR(32) NOT NULL UNIQUE,
    title VARCHAR(256) NOT NULL,
    cwe_code VARCHAR(32) NOT NULL,
    severity VARCHAR(16) NOT NULL, -- CRITICAL, HIGH, MEDIUM, LOW, INFO
    status VARCHAR(32) NOT NULL DEFAULT 'REMEDIATED', -- CONFIRMED, REMEDIATED, VERIFIED, FALSE_POSITIVE
    affected_component VARCHAR(256) NOT NULL,
    remediation_details TEXT,
    test_reference VARCHAR(256),
    detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    verified_by VARCHAR(128)
);

CREATE INDEX IF NOT EXISTS idx_ssf_finding_id ON support_security_findings (finding_id);
CREATE INDEX IF NOT EXISTS idx_ssf_severity ON support_security_findings (severity);
CREATE INDEX IF NOT EXISTS idx_ssf_status ON support_security_findings (status);

-- 3. SEED BASELINE SECURITY FINDINGS (SEC-01 TO SEC-08)
INSERT INTO support_security_findings (finding_id, title, cwe_code, severity, status, affected_component, remediation_details, test_reference, detected_at, verified_at, verified_by)
VALUES
    ('SEC-01', 'Missing Authorization on Legacy Fallback Queries', 'CWE-862', 'HIGH', 'REMEDIATED',
     'SupportTicketService / Query Layer', 'Enforced validateTenantAndObjectAccess across query boundaries',
     'SupportSecurityHardeningServiceTest#testTenantIsolationEnforcement', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot'),

    ('SEC-02', 'Insecure Direct Object Reference on Support Attachments', 'CWE-639', 'HIGH', 'REMEDIATED',
     'SupportAttachmentService', 'Re-verified ticket ownership and company tenancy prior to file streaming',
     'SupportSecurityHardeningServiceTest#testAntiIdorObjectAccess', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot'),

    ('SEC-03', 'Cross-Company Export Download Access Control', 'CWE-284', 'CRITICAL', 'REMEDIATED',
     'SupportExecutiveDashboardExportService', 'Enforced session authentication, caller scope re-verification and 7-day expiration check',
     'SupportExecutiveDashboardExportServiceTest#testTenantIsolationRejection', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot'),

    ('SEC-04', 'Spreadsheet Formula Injection in Exported Datasets', 'CWE-1236', 'HIGH', 'REMEDIATED',
     'ExecutiveExportCsvUtil', 'Neutralized leading =, +, -, @, tab, and CR characters with single quote prefix',
     'SupportExecutiveDashboardExportServiceTest#testFormulaInjectionNeutralization', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot'),

    ('SEC-05', 'Auditor Role Privilege Escalation & State Mutation', 'CWE-250', 'MEDIUM', 'REMEDIATED',
     'SupportSecurityEvaluator', 'Enforced isAuditorPrincipal zero-mutation guard across all mutation evaluator methods',
     'SupportSecurityHardeningServiceTest#testAuditorZeroMutationGuard', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot'),

    ('SEC-06', 'Sensitive Information Exposure in Exception Responses', 'CWE-200', 'MEDIUM', 'REMEDIATED',
     'GlobalExceptionHandler / Support Controllers', 'Sanitized error responses to prevent internal stack trace or entity leakages',
     'SupportSecurityHardeningServiceTest#testSensitiveDataSuppression', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot'),

    ('SEC-07', 'Unbounded Pagination and Resource Exhaustion', 'CWE-770', 'MEDIUM', 'REMEDIATED',
     'Support Controllers / Query Handlers', 'Applied strict size bounds (max 100 for queries, max 10,000 for batch exports)',
     'SupportSecurityHardeningServiceTest#testInputValidationBounds', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot'),

    ('SEC-08', 'SSRF Vulnerability in External Webhook Integrations', 'CWE-918', 'HIGH', 'REMEDIATED',
     'ExternalIntegrationService', 'Integrated IP/CIDR blocking and scheme validation for outbound webhook deliveries',
     'ExternalIntegrationServiceTest#testSsrfProtection', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'security-audit-bot')
ON CONFLICT (finding_id) DO NOTHING;

