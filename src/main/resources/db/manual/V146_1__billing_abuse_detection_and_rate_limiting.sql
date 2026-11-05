-- =========================================================================
-- HIRRAPP BILLING — MODULE 19: ADVANCED ABUSE DETECTION, RATE LIMITING & SECURITY INCIDENT RESPONSE
-- =========================================================================

-- 1. Billing Security Incidents Table
CREATE TABLE IF NOT EXISTS billing_security_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(128) NOT NULL UNIQUE,
    incident_type VARCHAR(64) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    actor_id VARCHAR(128),
    actor_email VARCHAR(150),
    tenant_id VARCHAR(100),
    client_ip VARCHAR(45),
    endpoint VARCHAR(255),
    correlation_id VARCHAR(128),
    summary VARCHAR(500) NOT NULL,
    details_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'NEW',
    event_count INT NOT NULL DEFAULT 1,
    last_observed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    investigated_by VARCHAR(150),
    investigation_notes TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for Incident Triage & Filtering
CREATE INDEX IF NOT EXISTS idx_sec_incidents_status_created ON billing_security_incidents (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sec_incidents_type_actor ON billing_security_incidents (incident_type, actor_id);
CREATE INDEX IF NOT EXISTS idx_sec_incidents_tenant ON billing_security_incidents (tenant_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sec_incidents_ip ON billing_security_incidents (client_ip, created_at DESC);

-- 2. Billing Temporary Restrictions (Cooling-off limits for abuse mitigation)
CREATE TABLE IF NOT EXISTS billing_temporary_restrictions (
    id BIGSERIAL PRIMARY KEY,
    restriction_id VARCHAR(128) NOT NULL UNIQUE,
    restriction_type VARCHAR(32) NOT NULL,
    target_identifier VARCHAR(150) NOT NULL,
    scope VARCHAR(64) NOT NULL DEFAULT 'ALL_BILLING',
    reason VARCHAR(500) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    released_by VARCHAR(150),
    released_at TIMESTAMP WITHOUT TIME ZONE,
    release_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for Fast Hot-Path Evaluation & Auto-Expiry Sweeps
CREATE INDEX IF NOT EXISTS idx_sec_restrictions_target ON billing_temporary_restrictions (target_identifier, scope, active, expires_at);
CREATE INDEX IF NOT EXISTS idx_sec_restrictions_active ON billing_temporary_restrictions (active, expires_at);

