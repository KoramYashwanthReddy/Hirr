-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V235.1
-- DOMAIN: CUSTOMER_IDENTITY_VERIFICATION_AND_SENSITIVE_OPERATIONS
-- MODULE: 19 - Customer Identity Verification & Sensitive Operation Authorization
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. CUSTOMER VERIFICATION POLICIES TABLE
CREATE TABLE IF NOT EXISTS customer_verification_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    operation_id VARCHAR(64) NOT NULL UNIQUE,
    operation_name VARCHAR(128) NOT NULL,
    description TEXT NOT NULL,
    risk_level VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    required_assurance_level VARCHAR(32) NOT NULL DEFAULT 'STEP_UP_OTP',
    supported_verification_methods VARCHAR(128) NOT NULL DEFAULT 'EMAIL_OTP,SECURITY_CODE',
    challenge_ttl_seconds INT NOT NULL DEFAULT 300,
    max_attempts INT NOT NULL DEFAULT 3,
    single_use_required BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_cvp_policy_id ON customer_verification_policies (policy_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_cvp_operation_id ON customer_verification_policies (operation_id);
CREATE INDEX IF NOT EXISTS idx_cvp_risk_level ON customer_verification_policies (risk_level);

-- 2. CUSTOMER VERIFICATION CHALLENGES TABLE
CREATE TABLE IF NOT EXISTS customer_verification_challenges (
    id BIGSERIAL PRIMARY KEY,
    challenge_id VARCHAR(64) NOT NULL UNIQUE,
    requester_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    requester_email VARCHAR(128) NOT NULL,
    subject_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    subject_email VARCHAR(128) NOT NULL,
    target_resource_type VARCHAR(64) NOT NULL,
    target_resource_id VARCHAR(64) NOT NULL,
    operation_id VARCHAR(64) NOT NULL,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    verification_method VARCHAR(32) NOT NULL DEFAULT 'EMAIL_OTP',
    hashed_verifier VARCHAR(256) NOT NULL,
    salt VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    consumed_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_cvc_challenge_id ON customer_verification_challenges (challenge_id);
CREATE INDEX IF NOT EXISTS idx_cvc_subject_user ON customer_verification_challenges (subject_user_id);
CREATE INDEX IF NOT EXISTS idx_cvc_operation ON customer_verification_challenges (operation_id);
CREATE INDEX IF NOT EXISTS idx_cvc_status ON customer_verification_challenges (status);
CREATE INDEX IF NOT EXISTS idx_cvc_expires_at ON customer_verification_challenges (expires_at);

-- 3. CUSTOMER VERIFICATION AUDIT LOG TABLE
CREATE TABLE IF NOT EXISTS customer_verification_audit_log (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    challenge_id VARCHAR(64),
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(128) NOT NULL,
    subject_user_id BIGINT NOT NULL,
    operation_id VARCHAR(64) NOT NULL,
    target_resource VARCHAR(128) NOT NULL,
    action VARCHAR(32) NOT NULL,
    result VARCHAR(32) NOT NULL,
    failure_reason VARCHAR(128),
    client_ip VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_cval_audit_id ON customer_verification_audit_log (audit_id);
CREATE INDEX IF NOT EXISTS idx_cval_challenge_id ON customer_verification_audit_log (challenge_id);
CREATE INDEX IF NOT EXISTS idx_cval_actor ON customer_verification_audit_log (actor_user_id);
CREATE INDEX IF NOT EXISTS idx_cval_subject ON customer_verification_audit_log (subject_user_id);
CREATE INDEX IF NOT EXISTS idx_cval_timestamp ON customer_verification_audit_log (timestamp DESC);

-- 4. SEED CANONICAL VERIFICATION POLICIES
INSERT INTO customer_verification_policies (policy_id, operation_id, operation_name, description, risk_level, required_assurance_level, supported_verification_methods, challenge_ttl_seconds, max_attempts, single_use_required)
VALUES
    ('POL-SEC-EMAIL-CHANGE', 'account.email.change', 'Account Email Modification', 'Changing primary account email address associated with user profile.', 'CRITICAL', 'STEP_UP_OTP', 'EMAIL_OTP,SECURITY_CODE', 300, 3, TRUE),
    ('POL-SEC-CREDENTIAL-RESET', 'account.credential.reset', 'Security Credential Reset', 'Resetting password or clearing MFA security tokens on behalf of customer.', 'CRITICAL', 'STEP_UP_OTP', 'EMAIL_OTP,SECURITY_CODE', 300, 3, TRUE),
    ('POL-CORP-OWNER-TRANSFER', 'company.ownership.transfer', 'Company Ownership Transfer', 'Transferring corporate primary ownership and billing signatory authority.', 'CRITICAL', 'MFA_HARDENED', 'EMAIL_OTP,SECURITY_CODE', 300, 3, TRUE),
    ('POL-FIN-REFUND-APPROVAL', 'billing.refund.approve', 'Billing Refund Authorization', 'Issuing direct customer financial refunds or high-value ledger credits.', 'HIGH', 'STEP_UP_OTP', 'EMAIL_OTP,SECURITY_CODE', 600, 3, TRUE),
    ('POL-DATA-UNREDACTED-EXPORT', 'support.data.unredacted_export', 'Export Unredacted Customer Data', 'Extracting raw personal identification or candidate payment audit history.', 'HIGH', 'STEP_UP_OTP', 'EMAIL_OTP,SECURITY_CODE', 600, 3, TRUE)
ON CONFLICT (policy_id) DO NOTHING;

-- 5. SEED BASELINE VERIFICATION AUDIT ENTRIES
INSERT INTO customer_verification_audit_log (audit_id, challenge_id, actor_user_id, actor_email, subject_user_id, operation_id, target_resource, action, result, client_ip)
VALUES
    ('AUD-VRF-001', 'CHL-BOOT-101', 2, 'lead.support@hyrrapp.com', 4, 'account.email.change', 'USER_ACCOUNT:4', 'CHALLENGE_INITIATED', 'SUCCESS', '192.168.1.10'),
    ('AUD-VRF-002', 'CHL-BOOT-101', 4, 'agent.triage@hyrrapp.com', 4, 'account.email.change', 'USER_ACCOUNT:4', 'VERIFICATION_SUCCESS', 'SUCCESS', '192.168.1.25')
ON CONFLICT (audit_id) DO NOTHING;

