-- =============================================================================
-- HIRRAPP MODULE 123: SECRETS MANAGEMENT, CREDENTIAL ROTATION & PRODUCTION CONFIGURATION SECURITY
-- Flyway Migration V295_37
-- =============================================================================

-- 1. app_secrets_metadata: Central registry of managed application secrets & cadence
CREATE TABLE IF NOT EXISTS app_secrets_metadata (
    id BIGSERIAL PRIMARY KEY,
    secret_key VARCHAR(120) NOT NULL UNIQUE,
    category VARCHAR(60) NOT NULL,
    description VARCHAR(255),
    active_version INT NOT NULL DEFAULT 1,
    status VARCHAR(40) NOT NULL DEFAULT 'ACTIVE',
    rotation_interval_days INT NOT NULL DEFAULT 90,
    last_rotated_at TIMESTAMP WITH TIME ZONE,
    next_rotation_due TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_secrets_meta_category ON app_secrets_metadata(category);
CREATE INDEX IF NOT EXISTS idx_secrets_meta_status ON app_secrets_metadata(status);

-- 2. app_secret_versions: Key versions for dual-key overlap & retirement tracking
CREATE TABLE IF NOT EXISTS app_secret_versions (
    id BIGSERIAL PRIMARY KEY,
    secret_key VARCHAR(120) NOT NULL REFERENCES app_secrets_metadata(secret_key) ON DELETE CASCADE,
    version_number INT NOT NULL,
    masked_preview VARCHAR(100) NOT NULL,
    state VARCHAR(40) NOT NULL DEFAULT 'ACTIVE',
    activated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    retirement_grace_expires_at TIMESTAMP WITH TIME ZONE,
    retired_at TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(100),
    CONSTRAINT uq_secret_version UNIQUE(secret_key, version_number)
);

CREATE INDEX IF NOT EXISTS idx_secret_ver_key_state ON app_secret_versions(secret_key, state);

-- 3. app_credential_rotation_jobs: Audit and coordination of rotation executions
CREATE TABLE IF NOT EXISTS app_credential_rotation_jobs (
    id BIGSERIAL PRIMARY KEY,
    rotation_id VARCHAR(80) NOT NULL UNIQUE,
    secret_key VARCHAR(120) NOT NULL,
    from_version INT NOT NULL,
    to_version INT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'INITIATED',
    rotated_by VARCHAR(100) NOT NULL,
    verification_outcome VARCHAR(255),
    overlap_window_minutes INT NOT NULL DEFAULT 1440,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_rotation_jobs_secret ON app_credential_rotation_jobs(secret_key);
CREATE INDEX IF NOT EXISTS idx_rotation_jobs_status ON app_credential_rotation_jobs(status);

-- 4. app_production_config_audits: Automated verification of production environment settings
CREATE TABLE IF NOT EXISTS app_production_config_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(80) NOT NULL UNIQUE,
    config_key VARCHAR(120) NOT NULL,
    environment VARCHAR(60) NOT NULL DEFAULT 'production',
    is_compliant BOOLEAN NOT NULL DEFAULT TRUE,
    severity VARCHAR(40) NOT NULL DEFAULT 'HIGH',
    validation_rule VARCHAR(100) NOT NULL,
    details VARCHAR(500),
    checked_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_config_audits_compliant ON app_production_config_audits(is_compliant);
CREATE INDEX IF NOT EXISTS idx_config_audits_env ON app_production_config_audits(environment);

-- 5. app_secrets_security_audit_ledger: Append-only cryptographic audit ledger
CREATE TABLE IF NOT EXISTS app_secrets_security_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(80) NOT NULL UNIQUE,
    secret_key VARCHAR(120) NOT NULL,
    action VARCHAR(60) NOT NULL,
    actor_username VARCHAR(100) NOT NULL,
    actor_role VARCHAR(80) NOT NULL,
    ip_address VARCHAR(60),
    outcome VARCHAR(40) NOT NULL,
    details TEXT,
    payload_sha256 VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_secrets_audit_key ON app_secrets_security_audit_ledger(secret_key);
CREATE INDEX IF NOT EXISTS idx_secrets_audit_created ON app_secrets_security_audit_ledger(created_at);

-- =============================================================================
-- SEED DATA: Managed Application Secrets & Baseline Versions
-- =============================================================================

INSERT INTO app_secrets_metadata (secret_key, category, description, active_version, status, rotation_interval_days, last_rotated_at, next_rotation_due)
VALUES
    ('jwt.signing.secret', 'JWT_SIGNING_KEY', 'Cryptographic HMAC key for issuing and verifying user and service JWTs', 1, 'ACTIVE', 30, CURRENT_TIMESTAMP - INTERVAL '10 days', CURRENT_TIMESTAMP + INTERVAL '20 days'),
    ('datasource.postgres.password', 'DATABASE_CREDENTIAL', 'Primary PostgreSQL transactional database authentication credential', 1, 'ACTIVE', 90, CURRENT_TIMESTAMP - INTERVAL '30 days', CURRENT_TIMESTAMP + INTERVAL '60 days'),
    ('redis.cluster.password', 'REDIS_CREDENTIAL', 'Distributed session cache and rate limiting Redis cluster password', 1, 'ACTIVE', 90, CURRENT_TIMESTAMP - INTERVAL '15 days', CURRENT_TIMESTAMP + INTERVAL '75 days'),
    ('razorpay.api.secret', 'PAYMENT_GATEWAY_KEY', 'Razorpay payment gateway API secret key for billing operations', 1, 'ACTIVE', 60, CURRENT_TIMESTAMP - INTERVAL '20 days', CURRENT_TIMESTAMP + INTERVAL '40 days'),
    ('webhook.support.secret', 'WEBHOOK_SIGNING_SECRET', 'HMAC SHA-256 secret for signing and verifying inbound/outbound support webhooks', 1, 'ACTIVE', 45, CURRENT_TIMESTAMP - INTERVAL '5 days', CURRENT_TIMESTAMP + INTERVAL '40 days'),
    ('sendgrid.api.key', 'EMAIL_PROVIDER_KEY', 'Transactional email dispatch API key for customer support notifications', 1, 'ACTIVE', 60, CURRENT_TIMESTAMP - INTERVAL '12 days', CURRENT_TIMESTAMP + INTERVAL '48 days'),
    ('encryption.envelope.master', 'ENCRYPTION_MASTER_KEY', 'Envelope encryption master key (AES-256-GCM) for protecting PII at rest', 1, 'ACTIVE', 180, CURRENT_TIMESTAMP - INTERVAL '40 days', CURRENT_TIMESTAMP + INTERVAL '140 days')
ON CONFLICT (secret_key) DO NOTHING;

INSERT INTO app_secret_versions (secret_key, version_number, masked_preview, state, activated_at, created_by)
VALUES
    ('jwt.signing.secret', 1, 'jwt_...9a8f', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '10 days', 'system'),
    ('datasource.postgres.password', 1, 'pg_...b3c2', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30 days', 'system'),
    ('redis.cluster.password', 1, 'rd_...7e11', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '15 days', 'system'),
    ('razorpay.api.secret', 1, 'rzp_live_...4f8a', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '20 days', 'system'),
    ('webhook.support.secret', 1, 'whsec_...19d2', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '5 days', 'system'),
    ('sendgrid.api.key', 1, 'SG....8b9c', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '12 days', 'system'),
    ('encryption.envelope.master', 1, 'aes_...ff20', 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '40 days', 'system')
ON CONFLICT (secret_key, version_number) DO NOTHING;

INSERT INTO app_production_config_audits (audit_id, config_key, environment, is_compliant, severity, validation_rule, details)
VALUES
    ('AUD-CFG-001', 'hyrrapp.jwt.secret', 'production', TRUE, 'CRITICAL', 'RULE-01', 'Production JWT signing key meets 256-bit entropy requirement (length >= 32 bytes)'),
    ('AUD-CFG-002', 'management.endpoints.web.exposure.include', 'production', TRUE, 'HIGH', 'RULE-02', 'Actuator web exposure restricted to health, info, and metrics; env and heapdump are blocked'),
    ('AUD-CFG-003', 'logging.level.root', 'production', TRUE, 'HIGH', 'RULE-03', 'Debug and trace logging disabled in production; root level is set to INFO'),
    ('AUD-CFG-004', 'spring.datasource.url', 'production', TRUE, 'HIGH', 'RULE-04', 'Database transport enforces SSL/TLS (sslmode=require)'),
    ('AUD-CFG-005', 'cors.allowed-origins', 'production', TRUE, 'CRITICAL', 'RULE-05', 'Wildcard CORS origin is disassociated from credential allowance'),
    ('AUD-CFG-006', 'springdoc.api-docs.enabled', 'production', TRUE, 'MEDIUM', 'RULE-06', 'Interactive API documentation is restricted to authenticated support administrators')
ON CONFLICT (audit_id) DO NOTHING;

