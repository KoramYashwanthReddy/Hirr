-- ==============================================================================
-- Migration: V295_36__advanced_identity_security_privileged_access.sql
-- Module: 122 — Advanced Identity Security, Privileged Access & Authorization Verification
-- Phase: 25 — Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance
-- System: HirrApp Ultimate Enterprise Support Platform
-- Description: Establishes privileged operation policies, step-up reauthentication,
--              privileged access approval requests, extended security profiles,
--              and append-only cryptographic IAM security audit ledgers.
-- ==============================================================================

-- 1. Privileged Operation Policies Table
CREATE TABLE IF NOT EXISTS iam_privileged_operation_policies (
    operation_code VARCHAR(64) PRIMARY KEY,
    operation_name VARCHAR(128) NOT NULL,
    required_permission VARCHAR(64) NOT NULL,
    requires_step_up_reauth BOOLEAN NOT NULL DEFAULT TRUE,
    max_reauth_age_seconds INT NOT NULL DEFAULT 900,
    disallow_self_modification BOOLEAN NOT NULL DEFAULT TRUE,
    disallow_last_admin_demotion BOOLEAN NOT NULL DEFAULT FALSE,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ipop_permission ON iam_privileged_operation_policies(required_permission);

-- 2. Step-Up Reauthentication Authorizations Table
CREATE TABLE IF NOT EXISTS iam_step_up_authorizations (
    auth_token VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(128) NOT NULL,
    operation_scope VARCHAR(64) NOT NULL,
    verified_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed BOOLEAN NOT NULL DEFAULT FALSE,
    consumed_at TIMESTAMP WITH TIME ZONE,
    ip_address VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS idx_isua_user_scope ON iam_step_up_authorizations(user_id, operation_scope);
CREATE INDEX IF NOT EXISTS idx_isua_expires_consumed ON iam_step_up_authorizations(expires_at, consumed);

-- 3. Privileged Access Requests Table (Dual-Control Workflow)
CREATE TABLE IF NOT EXISTS iam_privileged_access_requests (
    request_id VARCHAR(64) PRIMARY KEY,
    requester_id BIGINT NOT NULL,
    requester_email VARCHAR(128) NOT NULL,
    target_user_id BIGINT NOT NULL,
    target_user_email VARCHAR(128) NOT NULL,
    requested_role VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, APPROVED, REJECTED, EXPIRED
    approver_id BIGINT,
    approver_email VARCHAR(128),
    approval_decision VARCHAR(32),
    purpose TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ipar_status ON iam_privileged_access_requests(status);
CREATE INDEX IF NOT EXISTS idx_ipar_requester ON iam_privileged_access_requests(requester_id);
CREATE INDEX IF NOT EXISTS idx_ipar_target ON iam_privileged_access_requests(target_user_id);

-- 4. Extended User Security Profiles Table
CREATE TABLE IF NOT EXISTS iam_user_security_profiles (
    user_id BIGINT PRIMARY KEY,
    mfa_enforced_for_role BOOLEAN NOT NULL DEFAULT FALSE,
    mfa_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    last_password_change TIMESTAMP WITH TIME ZONE,
    failed_login_count INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMP WITH TIME ZONE,
    sessions_revoked_before TIMESTAMP WITH TIME ZONE,
    security_flags VARCHAR(255),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_iusp_locked ON iam_user_security_profiles(locked_until);

-- 5. Immutable Cryptographic IAM Security Audit Ledger Table (Append-Only)
CREATE TABLE IF NOT EXISTS iam_security_audit_ledger (
    audit_id VARCHAR(64) PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    actor_id BIGINT,
    actor_email VARCHAR(128) NOT NULL,
    target_id BIGINT,
    target_email VARCHAR(128),
    operation_scope VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'DENIED', -- SUCCESS, DENIED, BLOCKED, CHALLENGED
    details TEXT,
    event_digest_sha256 VARCHAR(128) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_isal_actor ON iam_security_audit_ledger(actor_email);
CREATE INDEX IF NOT EXISTS idx_isal_event_type ON iam_security_audit_ledger(event_type);
CREATE INDEX IF NOT EXISTS idx_isal_created_at ON iam_security_audit_ledger(created_at);

-- 6. Initial Seed Records for Privileged Operation Policies
INSERT INTO iam_privileged_operation_policies (
    operation_code, operation_name, required_permission, requires_step_up_reauth,
    max_reauth_age_seconds, disallow_self_modification, disallow_last_admin_demotion, description
) VALUES
('OP_ASSIGN_ADMIN_ROLE', 'Assign Administrative Role', 'iam.admin.assign', TRUE, 900, TRUE, TRUE, 'Elevates user account to platform administrator (ADMIN or SUPER_ADMIN).'),
('OP_DEMOTE_ADMIN_ROLE', 'Demote / Remove Admin Role', 'iam.admin.remove', TRUE, 900, TRUE, TRUE, 'Demotes administrator to regular user. Last Super Admin protection enforced.'),
('OP_SUSPEND_ACCOUNT', 'Suspend User Account', 'iam.account.suspend', TRUE, 900, TRUE, TRUE, 'Suspends account access with immediate real-time session invalidation.'),
('OP_MODIFY_SECURITY_CONFIG', 'Modify Platform Security Configuration', 'iam.config.modify', TRUE, 900, FALSE, FALSE, 'Alters tenant isolation, IAM policies, or platform security switches.'),
('OP_TRANSFER_OWNERSHIP', 'Transfer Company Ownership', 'company.ownership.transfer', TRUE, 900, TRUE, FALSE, 'Transfers company owner role to another verified company member.'),
('OP_REVOKE_SESSIONS', 'Bulk Revoke Active User Sessions', 'iam.session.revoke', FALSE, 1800, FALSE, FALSE, 'Invalidates all active JWT and refresh credentials for target user.')
ON CONFLICT (operation_code) DO NOTHING;

