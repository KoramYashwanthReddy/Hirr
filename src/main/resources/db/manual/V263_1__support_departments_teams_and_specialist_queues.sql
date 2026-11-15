-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V263.1
-- DOMAIN: SUPPORT_DEPARTMENTS_TEAMS_AND_SPECIALIST_QUEUES
-- MODULE: 52 - Support Team, Department & Specialist Queue Management
-- PHASE: 11 - Support Administration & Team Governance
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT DEPARTMENTS TABLE
CREATE TABLE IF NOT EXISTS support_departments (
    id BIGSERIAL PRIMARY KEY,
    department_id VARCHAR(64) NOT NULL UNIQUE,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    parent_department_id VARCHAR(64),
    manager_user_id BIGINT,
    manager_email VARCHAR(128),
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_support_dept_name_scope UNIQUE (name, scope_type, scope_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sd_dept_id ON support_departments (department_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_sd_code ON support_departments (code);
CREATE INDEX IF NOT EXISTS idx_sd_status ON support_departments (status);
CREATE INDEX IF NOT EXISTS idx_sd_scope ON support_departments (scope_type, scope_id);
CREATE INDEX IF NOT EXISTS idx_sd_parent ON support_departments (parent_department_id);

-- 2. SEED CANONICAL SUPPORT DEPARTMENTS
INSERT INTO support_departments (department_id, code, name, description, status, manager_email, scope_type, created_by)
VALUES
    ('DEPT-CUSTOMER-SUPPORT', 'CUSTOMER_SUPPORT', 'General Customer Support', 'Primary customer care, inquiry triage, candidate support, and general troubleshooting', 'ACTIVE', 'lead.support@hyrrapp.com', 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('DEPT-TECHNICAL-OPERATIONS', 'TECHNICAL_OPERATIONS', 'Technical Support & Engineering Escalations', 'Second-tier technical debugging, defect triaging, and system integrations', 'ACTIVE', 'specialist.tech@hyrrapp.com', 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('DEPT-BILLING-OPERATIONS', 'BILLING_OPERATIONS', 'Billing, Payments & Financial Operations', 'Subscription billing, payment anomalies, tax invoicing, and credit reconciliation', 'ACTIVE', 'admin@hyrrapp.com', 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('DEPT-TRUST-SAFETY', 'TRUST_SAFETY', 'Trust, Safety & Security Investigations', 'Identity verification challenges, fraud detection, account takeovers, and safety policy violations', 'ACTIVE', 'admin@hyrrapp.com', 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('DEPT-ESCALATIONS', 'ESCALATION_OPERATIONS', 'Support Escalations & Critical Response', 'Multi-level operational escalation routing, critical incident management, and ownership handoffs', 'ACTIVE', 'lead.support@hyrrapp.com', 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('DEPT-CUSTOMER-SUCCESS', 'CUSTOMER_SUCCESS', 'Customer Success & Enterprise Accounts', 'Dedicated enterprise accounts, tenant-scoped onboarding, and account health oversight', 'ACTIVE', 'enterprise.support@partner.com', 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('DEPT-SUPPORT-QUALITY', 'SUPPORT_QUALITY', 'Support Quality & Audit Governance', 'Independent support quality auditing, conversation sampling, and SLA compliance review', 'ACTIVE', 'auditor.compliance@hyrrapp.com', 'GLOBAL', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (department_id) DO NOTHING;

-- 3. ENHANCE SUPPORT TEAMS WITH DEPARTMENT REFERENCE
ALTER TABLE support_teams ADD COLUMN IF NOT EXISTS department_id VARCHAR(64);
CREATE INDEX IF NOT EXISTS idx_st_department_id ON support_teams (department_id);

UPDATE support_teams SET department_id = 'DEPT-CUSTOMER-SUPPORT' WHERE team_id = 'STM-GLOBAL-TIER1' AND department_id IS NULL;
UPDATE support_teams SET department_id = 'DEPT-TECHNICAL-OPERATIONS' WHERE team_id = 'STM-TECH-ESCALATIONS' AND department_id IS NULL;
UPDATE support_teams SET department_id = 'DEPT-BILLING-OPERATIONS' WHERE team_id = 'STM-BILLING-OPERATIONS' AND department_id IS NULL;
UPDATE support_teams SET department_id = 'DEPT-CUSTOMER-SUCCESS' WHERE team_id = 'STM-ACME-DEDICATED' AND department_id IS NULL;
UPDATE support_teams SET department_id = 'DEPT-SUPPORT-QUALITY' WHERE team_id = 'STM-AUDIT-COMPLIANCE' AND department_id IS NULL;

-- 4. ENHANCE SUPPORT QUEUES WITH DEPARTMENT & TEAM ASSOCIATIONS AND SPECIALIST ROLES
ALTER TABLE support_queues ADD COLUMN IF NOT EXISTS department_id VARCHAR(64);
ALTER TABLE support_queues ADD COLUMN IF NOT EXISTS team_id VARCHAR(64);
ALTER TABLE support_queues ADD COLUMN IF NOT EXISTS specialist_role_requirement VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_sq_dept_team ON support_queues (department_id, team_id);
CREATE INDEX IF NOT EXISTS idx_sq_team ON support_queues (team_id);

UPDATE support_queues SET department_id = 'DEPT-CUSTOMER-SUPPORT', team_id = 'STM-GLOBAL-TIER1' WHERE queue_id = 'QUEUE-GENERAL-INTAKE' AND department_id IS NULL;
UPDATE support_queues SET department_id = 'DEPT-TECHNICAL-OPERATIONS', team_id = 'STM-TECH-ESCALATIONS', specialist_role_requirement = 'SPECIALIST' WHERE queue_id = 'QUEUE-TECHNICAL-ESCALATIONS' AND department_id IS NULL;
UPDATE support_queues SET department_id = 'DEPT-BILLING-OPERATIONS', team_id = 'STM-BILLING-OPERATIONS', specialist_role_requirement = 'SPECIALIST' WHERE queue_id = 'QUEUE-BILLING-FINANCE' AND department_id IS NULL;
UPDATE support_queues SET department_id = 'DEPT-TRUST-SAFETY', specialist_role_requirement = 'SPECIALIST' WHERE queue_id = 'QUEUE-ACCOUNT-VERIFICATION' AND department_id IS NULL;
UPDATE support_queues SET department_id = 'DEPT-CUSTOMER-SUCCESS', team_id = 'STM-ACME-DEDICATED' WHERE queue_id = 'QUEUE-ENTERPRISE-ACME' AND department_id IS NULL;
UPDATE support_queues SET department_id = 'DEPT-ESCALATIONS', team_id = 'STM-TECH-ESCALATIONS', specialist_role_requirement = 'LEAD' WHERE queue_id = 'QUEUE-VIP-HIGH-IMPACT' AND department_id IS NULL;

