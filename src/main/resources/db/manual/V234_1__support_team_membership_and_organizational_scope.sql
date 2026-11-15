-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V234.1
-- DOMAIN: SUPPORT_TEAM_MEMBERSHIP_AND_ORGANIZATIONAL_SCOPE
-- MODULE: 18 - Support Team Membership, Organizational Scope & Agent Access Management
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT TEAMS TABLE
CREATE TABLE IF NOT EXISTS support_teams (
    id BIGSERIAL PRIMARY KEY,
    team_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    description TEXT NOT NULL,
    department VARCHAR(64) NOT NULL DEFAULT 'CUSTOMER_SUPPORT',
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    manager_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    manager_email VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_support_team_name_scope UNIQUE (name, scope_type, scope_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_st_team_id ON support_teams (team_id);
CREATE INDEX IF NOT EXISTS idx_st_department ON support_teams (department);
CREATE INDEX IF NOT EXISTS idx_st_scope ON support_teams (scope_type, scope_id);
CREATE INDEX IF NOT EXISTS idx_st_status ON support_teams (status);
CREATE INDEX IF NOT EXISTS idx_st_manager ON support_teams (manager_user_id);

-- 2. SUPPORT TEAM MEMBERSHIPS TABLE
CREATE TABLE IF NOT EXISTS support_team_memberships (
    id BIGSERIAL PRIMARY KEY,
    membership_id VARCHAR(64) NOT NULL UNIQUE,
    team_id VARCHAR(64) NOT NULL REFERENCES support_teams(team_id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_email VARCHAR(128) NOT NULL,
    team_role VARCHAR(32) NOT NULL DEFAULT 'MEMBER',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    added_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    reason TEXT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_support_team_member UNIQUE (team_id, user_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stm_membership_id ON support_team_memberships (membership_id);
CREATE INDEX IF NOT EXISTS idx_stm_team_id ON support_team_memberships (team_id);
CREATE INDEX IF NOT EXISTS idx_stm_user_id ON support_team_memberships (user_id);
CREATE INDEX IF NOT EXISTS idx_stm_status ON support_team_memberships (status);
CREATE INDEX IF NOT EXISTS idx_stm_status_expiry ON support_team_memberships (status, expires_at);

-- 3. SUPPORT TEAM AUDIT LOG TABLE
CREATE TABLE IF NOT EXISTS support_team_audit_log (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    entity_type VARCHAR(32) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    team_id VARCHAR(64) NOT NULL,
    user_id BIGINT,
    action VARCHAR(32) NOT NULL,
    previous_state TEXT,
    new_state TEXT NOT NULL,
    acting_admin VARCHAR(128) NOT NULL,
    reason TEXT NOT NULL,
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stal_audit_id ON support_team_audit_log (audit_id);
CREATE INDEX IF NOT EXISTS idx_stal_team_id ON support_team_audit_log (team_id);
CREATE INDEX IF NOT EXISTS idx_stal_user_id ON support_team_audit_log (user_id);
CREATE INDEX IF NOT EXISTS idx_stal_timestamp ON support_team_audit_log (timestamp DESC);

-- 4. SEED CANONICAL SUPPORT TEAMS
INSERT INTO support_teams (team_id, name, description, department, scope_type, scope_id, manager_user_id, manager_email, status, created_by)
VALUES
    ('STM-GLOBAL-TIER1', 'Tier 1 Global Intake & Triage', 'Primary intake team for general candidate and user inquiries across the platform.', 'CUSTOMER_SUPPORT', 'GLOBAL', NULL, 2, 'lead.support@hyrrapp.com', 'ACTIVE', 'SYSTEM_BOOTSTRAP'),
    ('STM-TECH-ESCALATIONS', 'Tier 2 Technical Escalations', 'Engineering-focused support team for complex system errors and integration issues.', 'TECHNICAL_OPERATIONS', 'GLOBAL', NULL, 2, 'lead.support@hyrrapp.com', 'ACTIVE', 'SYSTEM_BOOTSTRAP'),
    ('STM-BILLING-OPERATIONS', 'Billing & Financial Inquiries', 'Specialized team resolving invoicing, subscription adjustments, and payment questions.', 'BILLING_OPERATIONS', 'GLOBAL', NULL, 1, 'admin@hyrrapp.com', 'ACTIVE', 'SYSTEM_BOOTSTRAP'),
    ('STM-ACME-DEDICATED', 'Acme Corp Dedicated Support', 'Company-scoped enterprise support team dedicated exclusively to Acme Corp.', 'ENTERPRISE_ACCOUNTS', 'COMPANY', 'COMP-ACME-CORP', 2, 'lead.support@hyrrapp.com', 'ACTIVE', 'SYSTEM_BOOTSTRAP'),
    ('STM-AUDIT-COMPLIANCE', 'Support Compliance & Auditing', 'Read-only compliance and audit observation team.', 'COMPLIANCE', 'GLOBAL', NULL, 1, 'admin@hyrrapp.com', 'ACTIVE', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (team_id) DO NOTHING;

-- 5. SEED CANONICAL TEAM MEMBERSHIPS
INSERT INTO support_team_memberships (membership_id, team_id, user_id, user_email, team_role, status, added_by, reason)
VALUES
    ('MEM-1001', 'STM-GLOBAL-TIER1', 2, 'lead.support@hyrrapp.com', 'LEAD', 'ACTIVE', 'SYSTEM_BOOTSTRAP', 'Assigned as Lead of Tier 1 Global Intake'),
    ('MEM-1002', 'STM-GLOBAL-TIER1', 4, 'agent.triage@hyrrapp.com', 'MEMBER', 'ACTIVE', 'lead.support@hyrrapp.com', 'Onboarded Tier 1 support agent'),
    ('MEM-1003', 'STM-TECH-ESCALATIONS', 3, 'specialist.tech@hyrrapp.com', 'SPECIALIST', 'ACTIVE', 'lead.support@hyrrapp.com', 'Assigned technical escalations specialist'),
    ('MEM-1004', 'STM-ACME-DEDICATED', 6, 'enterprise.support@partner.com', 'MEMBER', 'ACTIVE', 'lead.support@hyrrapp.com', 'Designated Acme Corp enterprise support rep'),
    ('MEM-1005', 'STM-AUDIT-COMPLIANCE', 5, 'auditor.compliance@hyrrapp.com', 'SPECIALIST', 'ACTIVE', 'admin@hyrrapp.com', 'Quarterly compliance auditor assignment')
ON CONFLICT (team_id, user_id) DO NOTHING;

-- 6. SEED AUDIT LOG FOR TEAMS
INSERT INTO support_team_audit_log (audit_id, entity_type, entity_id, team_id, user_id, action, previous_state, new_state, acting_admin, reason)
VALUES
    ('AUD-TM-001', 'TEAM', 'STM-GLOBAL-TIER1', 'STM-GLOBAL-TIER1', 2, 'TEAM_CREATED', 'NONE', 'ACTIVE', 'SYSTEM_BOOTSTRAP', 'Bootstrap initial Tier 1 Support Team'),
    ('AUD-TM-002', 'MEMBERSHIP', 'MEM-1002', 'STM-GLOBAL-TIER1', 4, 'MEMBER_ADDED', 'NONE', 'ACTIVE', 'lead.support@hyrrapp.com', 'Agent added to Tier 1 roster')
ON CONFLICT (audit_id) DO NOTHING;

