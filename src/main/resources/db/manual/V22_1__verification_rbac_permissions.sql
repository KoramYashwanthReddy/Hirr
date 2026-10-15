-- Module 22: Role-Based Access Control & Verification Permissions
-- Migration script for manual execution or pipeline deployment.

BEGIN;

-- 1. Index security actions and stages on verification_audit_events for faster audit queries
CREATE INDEX IF NOT EXISTS idx_verif_audit_action ON verification_audit_events (action);
CREATE INDEX IF NOT EXISTS idx_verif_audit_stage ON verification_audit_events (stage);
CREATE INDEX IF NOT EXISTS idx_verif_audit_actor_email ON verification_audit_events (actor_email);

-- 2. Platform Security Audit Log for Authorization Violations and Privileged Overrides
CREATE TABLE IF NOT EXISTS verification_security_events (
    id BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(100),
    company_id BIGINT,
    actor_email VARCHAR(120) NOT NULL,
    actor_role VARCHAR(50),
    outcome VARCHAR(30) NOT NULL DEFAULT 'DENIED',
    ip_address VARCHAR(45),
    user_agent VARCHAR(255),
    reason TEXT,
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_evt_event_type ON verification_security_events (event_type);
CREATE INDEX IF NOT EXISTS idx_sec_evt_company_id ON verification_security_events (company_id);
CREATE INDEX IF NOT EXISTS idx_sec_evt_actor_email ON verification_security_events (actor_email);
CREATE INDEX IF NOT EXISTS idx_sec_evt_created_at ON verification_security_events (created_at DESC);

-- 3. Ensure company_role_permissions table exists with appropriate constraints
CREATE TABLE IF NOT EXISTS company_role_permissions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    role VARCHAR(50) NOT NULL,
    access_scope_description VARCHAR(255),
    permissions TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_company_role UNIQUE (company_id, role)
);

CREATE INDEX IF NOT EXISTS idx_company_role_perm_comp_role ON company_role_permissions (company_id, role);

COMMIT;
