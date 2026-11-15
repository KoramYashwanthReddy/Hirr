-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V233.1
-- DOMAIN: SUPPORT_AUTHORIZATION_AND_PERMISSION_POLICIES
-- MODULE: 17 - Fine-Grained Authorization, Permission Policies & Access Enforcement
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT PERMISSIONS CATALOG TABLE
CREATE TABLE IF NOT EXISTS support_permissions (
    id BIGSERIAL PRIMARY KEY,
    permission_id VARCHAR(64) NOT NULL UNIQUE,
    domain VARCHAR(32) NOT NULL,
    action VARCHAR(32) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description TEXT NOT NULL,
    sensitivity VARCHAR(32) NOT NULL DEFAULT 'STANDARD',
    supported_scopes VARCHAR(64) NOT NULL DEFAULT 'GLOBAL,COMPANY',
    requires_audit BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sp_permission_id ON support_permissions (permission_id);
CREATE INDEX IF NOT EXISTS idx_sp_domain ON support_permissions (domain);
CREATE INDEX IF NOT EXISTS idx_sp_sensitivity ON support_permissions (sensitivity);

-- 2. SUPPORT ROLE PERMISSION MAPPING TABLE
CREATE TABLE IF NOT EXISTS support_role_permissions (
    id BIGSERIAL PRIMARY KEY,
    role_code VARCHAR(64) NOT NULL,
    permission_id VARCHAR(64) NOT NULL REFERENCES support_permissions(permission_id) ON DELETE CASCADE,
    granted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    granted_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    CONSTRAINT uk_role_permission UNIQUE (role_code, permission_id)
);

CREATE INDEX IF NOT EXISTS idx_srp_role_code ON support_role_permissions (role_code);
CREATE INDEX IF NOT EXISTS idx_srp_permission_id ON support_role_permissions (permission_id);

-- 3. SUPPORT ACCESS DENIAL AUDIT LOG TABLE
CREATE TABLE IF NOT EXISTS support_access_denials (
    id BIGSERIAL PRIMARY KEY,
    denial_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(128),
    permission_id VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64),
    resource_id VARCHAR(64),
    scope_type VARCHAR(32) DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    denial_reason VARCHAR(128) NOT NULL,
    client_ip VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sad_denial_id ON support_access_denials (denial_id);
CREATE INDEX IF NOT EXISTS idx_sad_user_id ON support_access_denials (user_id);
CREATE INDEX IF NOT EXISTS idx_sad_permission ON support_access_denials (permission_id);
CREATE INDEX IF NOT EXISTS idx_sad_timestamp ON support_access_denials (timestamp DESC);

-- 4. SEED CANONICAL SUPPORT PERMISSIONS
INSERT INTO support_permissions (permission_id, domain, action, name, description, sensitivity, supported_scopes, requires_audit)
VALUES
    ('support.dashboard.read', 'DASHBOARD', 'READ', 'View Support Dashboard', 'Access operational metrics, ticket throughput, and support overview widgets', 'LOW', 'GLOBAL,COMPANY', FALSE),
    ('support.ticket.read', 'TICKET', 'READ', 'View Support Tickets', 'Inspect ticket details, history, metadata, and status', 'STANDARD', 'GLOBAL,COMPANY', FALSE),
    ('support.ticket.create', 'TICKET', 'CREATE', 'Create Support Ticket', 'Initiate intake tickets on behalf of users or internal teams', 'STANDARD', 'GLOBAL,COMPANY', TRUE),
    ('support.ticket.update', 'TICKET', 'UPDATE', 'Update Ticket Details', 'Modify priority, status, categorization, and metadata of tickets', 'STANDARD', 'GLOBAL,COMPANY', TRUE),
    ('support.ticket.assign', 'TICKET', 'ASSIGN', 'Assign Support Tickets', 'Allocate tickets to specific support agents or queues', 'HIGH', 'GLOBAL,COMPANY', TRUE),
    ('support.ticket.escalate', 'TICKET', 'ESCALATE', 'Escalate Support Ticket', 'Trigger emergency SLA escalation or transfer to tier 2/3 engineering', 'HIGH', 'GLOBAL,COMPANY', TRUE),
    ('support.ticket.close', 'TICKET', 'CLOSE', 'Resolve & Close Ticket', 'Mark ticket as successfully resolved and close lifecycle workflow', 'HIGH', 'GLOBAL,COMPANY', TRUE),
    ('support.conversation.read', 'CONVERSATION', 'READ', 'Read Customer Conversations', 'Inspect user messages, public thread comments, and inquiry text', 'STANDARD', 'GLOBAL,COMPANY', FALSE),
    ('support.conversation.reply', 'CONVERSATION', 'REPLY', 'Reply to Customer Inquiry', 'Post outbound official communications to candidates or hiring teams', 'STANDARD', 'GLOBAL,COMPANY', TRUE),
    ('support.internal_note.read', 'NOTE', 'READ', 'Read Internal Team Notes', 'Inspect private internal support staff collaboration notes', 'STANDARD', 'GLOBAL,COMPANY', FALSE),
    ('support.internal_note.create', 'NOTE', 'CREATE', 'Post Internal Team Note', 'Append private operational notes visible only to internal staff', 'STANDARD', 'GLOBAL,COMPANY', TRUE),
    ('support.attachment.read', 'ATTACHMENT', 'READ', 'Download Attachments', 'View diagnostic files, screenshots, and logs uploaded to support cases', 'STANDARD', 'GLOBAL,COMPANY', FALSE),
    ('support.attachment.upload', 'ATTACHMENT', 'UPLOAD', 'Upload Attachments', 'Attach diagnostic logs, test artifacts, or documents to ticket context', 'STANDARD', 'GLOBAL,COMPANY', TRUE),
    ('support.identity.read', 'IDENTITY', 'READ', 'Inspect Support Role Grants', 'View active and historical support role assignments across staff', 'HIGH', 'GLOBAL,COMPANY', FALSE),
    ('support.identity.manage', 'IDENTITY', 'MANAGE', 'Manage Support Role Grants', 'Grant, suspend, reinstate, and revoke support roles for users', 'CRITICAL', 'GLOBAL', TRUE),
    ('support.authorization.read', 'AUTHORIZATION', 'READ', 'Inspect Authorization Policies', 'View role-to-permission matrix, scopes, and active access rules', 'HIGH', 'GLOBAL', FALSE),
    ('support.authorization.manage', 'AUTHORIZATION', 'MANAGE', 'Manage Authorization Policies', 'Update permission mappings, simulate policies, and enforce constraints', 'CRITICAL', 'GLOBAL', TRUE),
    ('support.audit.read', 'AUDIT', 'READ', 'Inspect Support Audit Trail', 'View immutable audit log of support actions, denials, and mutations', 'HIGH', 'GLOBAL,COMPANY', TRUE)
ON CONFLICT (permission_id) DO NOTHING;

-- 5. SEED CANONICAL ROLE-TO-PERMISSION MAPPINGS
-- TIER 1: SUPPORT_AGENT
INSERT INTO support_role_permissions (role_code, permission_id, granted_by) VALUES
    ('SUPPORT_AGENT', 'support.dashboard.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.ticket.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.ticket.create', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.ticket.update', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.conversation.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.conversation.reply', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.internal_note.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.internal_note.create', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.attachment.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AGENT', 'support.attachment.upload', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (role_code, permission_id) DO NOTHING;

-- TIER 2: SUPPORT_SPECIALIST (All Agent permissions + Escalate + Read Audits)
INSERT INTO support_role_permissions (role_code, permission_id, granted_by) VALUES
    ('SUPPORT_SPECIALIST', 'support.dashboard.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.ticket.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.ticket.create', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.ticket.update', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.ticket.escalate', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.conversation.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.conversation.reply', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.internal_note.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.internal_note.create', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.attachment.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.attachment.upload', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_SPECIALIST', 'support.audit.read', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (role_code, permission_id) DO NOTHING;

-- TIER 3: SUPPORT_MANAGER (All Specialist permissions + Assign + Close + Identity Read + Auth Read)
INSERT INTO support_role_permissions (role_code, permission_id, granted_by) VALUES
    ('SUPPORT_MANAGER', 'support.dashboard.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.ticket.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.ticket.create', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.ticket.update', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.ticket.assign', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.ticket.escalate', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.ticket.close', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.conversation.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.conversation.reply', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.internal_note.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.internal_note.create', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.attachment.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.attachment.upload', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.identity.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.authorization.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_MANAGER', 'support.audit.read', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (role_code, permission_id) DO NOTHING;

-- PLATFORM & SUPPORT ADMINISTRATORS: SUPPORT_ADMIN, ADMIN, SUPER_ADMIN
INSERT INTO support_role_permissions (role_code, permission_id, granted_by)
SELECT 'SUPPORT_ADMIN', permission_id, 'SYSTEM_BOOTSTRAP' FROM support_permissions
ON CONFLICT (role_code, permission_id) DO NOTHING;

INSERT INTO support_role_permissions (role_code, permission_id, granted_by)
SELECT 'ADMIN', permission_id, 'SYSTEM_BOOTSTRAP' FROM support_permissions
ON CONFLICT (role_code, permission_id) DO NOTHING;

INSERT INTO support_role_permissions (role_code, permission_id, granted_by)
SELECT 'SUPER_ADMIN', permission_id, 'SYSTEM_BOOTSTRAP' FROM support_permissions
ON CONFLICT (role_code, permission_id) DO NOTHING;

-- AUDITOR: SUPPORT_AUDITOR (Read-only access across all operational domains)
INSERT INTO support_role_permissions (role_code, permission_id, granted_by) VALUES
    ('SUPPORT_AUDITOR', 'support.dashboard.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AUDITOR', 'support.ticket.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AUDITOR', 'support.conversation.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AUDITOR', 'support.internal_note.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AUDITOR', 'support.attachment.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AUDITOR', 'support.identity.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AUDITOR', 'support.authorization.read', 'SYSTEM_BOOTSTRAP'),
    ('SUPPORT_AUDITOR', 'support.audit.read', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (role_code, permission_id) DO NOTHING;

