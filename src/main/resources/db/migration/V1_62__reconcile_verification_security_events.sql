-- Forward-only reconciliation of legacy verification_security_events from V22_1__verification_rbac_permissions.sql
-- Preserves existing table/data on upgraded databases and achieves 385/385 manual SQL table parity on clean installs.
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
