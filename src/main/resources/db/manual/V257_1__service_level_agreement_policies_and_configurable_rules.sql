-- =========================================================================
-- V257_1__service_level_agreement_policies_and_configurable_rules.sql
-- Module 46: Service-Level Agreement Policy Service & Configurable SLA Rules
-- Phase 10: SLA & Escalation Services
-- =========================================================================

CREATE TABLE IF NOT EXISTS support_sla_policies (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    tenant_id VARCHAR(64),
    version INT NOT NULL DEFAULT 1,
    is_default BOOLEAN NOT NULL DEFAULT false,
    matching_conditions_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    activated_at TIMESTAMP WITH TIME ZONE,
    deactivated_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(128),
    last_updated_by VARCHAR(128)
);

CREATE TABLE IF NOT EXISTS support_sla_commitments (
    id VARCHAR(64) PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL REFERENCES support_sla_policies(id) ON DELETE CASCADE,
    commitment_type VARCHAR(32) NOT NULL,
    target_minutes BIGINT NOT NULL,
    business_hours_only BOOLEAN NOT NULL DEFAULT true
);

CREATE TABLE IF NOT EXISTS support_sla_policy_versions (
    id VARCHAR(64) PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL REFERENCES support_sla_policies(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    snapshot_json TEXT NOT NULL,
    changed_by VARCHAR(128),
    change_reason VARCHAR(512),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS support_ticket_sla_assignments (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    policy_id VARCHAR(64) NOT NULL,
    policy_version INT NOT NULL,
    resolved_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolution_outcome VARCHAR(32) NOT NULL,
    resolution_rationale VARCHAR(512)
);

CREATE INDEX IF NOT EXISTS idx_sla_pol_status ON support_sla_policies(status);
CREATE INDEX IF NOT EXISTS idx_sla_pol_scope ON support_sla_policies(scope);
CREATE INDEX IF NOT EXISTS idx_sla_pol_tenant ON support_sla_policies(tenant_id);
CREATE INDEX IF NOT EXISTS idx_sla_pol_default ON support_sla_policies(is_default);
CREATE INDEX IF NOT EXISTS idx_sla_commit_policy ON support_sla_commitments(policy_id);
CREATE INDEX IF NOT EXISTS idx_sla_assign_ticket ON support_ticket_sla_assignments(ticket_reference);

-- Seed Initial SLA Policies
INSERT INTO support_sla_policies (
    id, name, description, status, scope, tenant_id, version, is_default,
    matching_conditions_json, created_at, updated_at, activated_at, created_by
) VALUES (
    'SLA-POL-GLOBAL-DEF', 'Standard Global Baseline SLA',
    'Default SLA policy for standard support tickets without specialized classification',
    'ACTIVE', 'GLOBAL', NULL, 1, true,
    '{}', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'SYSTEM_ADMIN'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_sla_commitments (id, policy_id, commitment_type, target_minutes, business_hours_only)
VALUES
    ('SLA-COM-GLB-1', 'SLA-POL-GLOBAL-DEF', 'FIRST_RESPONSE', 240, true),
    ('SLA-COM-GLB-2', 'SLA-POL-GLOBAL-DEF', 'RESOLUTION', 1440, true)
ON CONFLICT (id) DO NOTHING;

INSERT INTO support_sla_policies (
    id, name, description, status, scope, tenant_id, version, is_default,
    matching_conditions_json, created_at, updated_at, activated_at, created_by
) VALUES (
    'SLA-POL-CRIT-TECH', 'Critical Technical Incident SLA',
    'Accelerated SLA for P1/Critical technical and infrastructure issues',
    'ACTIVE', 'GLOBAL', NULL, 1, false,
    '{"priorities":["CRITICAL","HIGH"],"severities":["SEV-1","SEV-2"],"categoryCodes":["TECH_ISSUE","SECURITY"]}',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'SYSTEM_ADMIN'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_sla_commitments (id, policy_id, commitment_type, target_minutes, business_hours_only)
VALUES
    ('SLA-COM-CRT-1', 'SLA-POL-CRIT-TECH', 'FIRST_RESPONSE', 15, false),
    ('SLA-COM-CRT-2', 'SLA-POL-CRIT-TECH', 'RESOLUTION', 120, false)
ON CONFLICT (id) DO NOTHING;

INSERT INTO support_sla_policies (
    id, name, description, status, scope, tenant_id, version, is_default,
    matching_conditions_json, created_at, updated_at, activated_at, created_by
) VALUES (
    'SLA-POL-BILLING-FAST', 'Billing & Invoice Priority SLA',
    'High-priority commitments for customer billing disputes and payments',
    'ACTIVE', 'GLOBAL', NULL, 1, false,
    '{"categoryCodes":["BILLING"]}',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'SYSTEM_ADMIN'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_sla_commitments (id, policy_id, commitment_type, target_minutes, business_hours_only)
VALUES
    ('SLA-COM-BIL-1', 'SLA-POL-BILLING-FAST', 'FIRST_RESPONSE', 60, true),
    ('SLA-COM-BIL-2', 'SLA-POL-BILLING-FAST', 'RESOLUTION', 480, true)
ON CONFLICT (id) DO NOTHING;

