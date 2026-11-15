-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V254.1
-- DOMAIN: SUPPORT_ROLE_AND_AUTHORITY_BRIDGE
-- MODULE: SRUI-06 - Support Role Database Integration, Schema Migration & Existing Identity Reuse
-- AUTHOR: HirrApp Enterprise Architecture & Security Team
-- ==============================================================================

-- 1. Ensure support_role_assignments table exists with full schema
CREATE TABLE IF NOT EXISTS support_role_assignments (
    id BIGSERIAL PRIMARY KEY,
    assignment_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_email VARCHAR(128) NOT NULL,
    support_role VARCHAR(64) NOT NULL,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    assignment_reason TEXT NOT NULL,
    assigned_by VARCHAR(128) NOT NULL,
    suspended_by VARCHAR(128),
    suspension_reason TEXT,
    revoked_by VARCHAR(128),
    revocation_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_support_role_scope UNIQUE (user_id, support_role, scope_type, scope_id)
);

-- 2. Indexes on support_role_assignments
CREATE UNIQUE INDEX IF NOT EXISTS idx_sra_assignment_id ON support_role_assignments (assignment_id);
CREATE INDEX IF NOT EXISTS idx_sra_user_id ON support_role_assignments (user_id);
CREATE INDEX IF NOT EXISTS idx_sra_role_status ON support_role_assignments (support_role, status);
CREATE INDEX IF NOT EXISTS idx_sra_scope ON support_role_assignments (scope_type, scope_id);
CREATE INDEX IF NOT EXISTS idx_sra_status_expiry ON support_role_assignments (status, expires_at);
CREATE INDEX IF NOT EXISTS idx_sra_user_status ON support_role_assignments (user_id, status);

-- 3. Add explicit check constraints on support_role_assignments
ALTER TABLE support_role_assignments DROP CONSTRAINT IF EXISTS chk_sra_support_role;
ALTER TABLE support_role_assignments ADD CONSTRAINT chk_sra_support_role 
    CHECK (support_role IN ('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR'));

ALTER TABLE support_role_assignments DROP CONSTRAINT IF EXISTS chk_sra_status;
ALTER TABLE support_role_assignments ADD CONSTRAINT chk_sra_status 
    CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REVOKED', 'EXPIRED'));

ALTER TABLE support_role_assignments DROP CONSTRAINT IF EXISTS chk_sra_scope_type;
ALTER TABLE support_role_assignments ADD CONSTRAINT chk_sra_scope_type 
    CHECK (scope_type IN ('GLOBAL', 'COMPANY', 'TEAM'));

-- 4. Ensure support_role_audit_log table exists
CREATE TABLE IF NOT EXISTS support_role_audit_log (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    assignment_id VARCHAR(64) NOT NULL REFERENCES support_role_assignments(assignment_id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    acting_admin VARCHAR(128) NOT NULL,
    reason TEXT NOT NULL,
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 5. Indexes on support_role_audit_log
CREATE UNIQUE INDEX IF NOT EXISTS idx_sral_audit_id ON support_role_audit_log (audit_id);
CREATE INDEX IF NOT EXISTS idx_sral_assignment_id ON support_role_audit_log (assignment_id);
CREATE INDEX IF NOT EXISTS idx_sral_user_id ON support_role_audit_log (user_id);
CREATE INDEX IF NOT EXISTS idx_sral_timestamp ON support_role_audit_log (timestamp DESC);

