-- =============================================================================
-- Module 104 — Secrets Management, Encryption, API Protection & Service Identity Security
-- Phase 21 — Security, Privacy & Compliance
-- Flyway Database Migration: V295_18
-- =============================================================================

-- 1. Service Identities (Machine-to-Machine Credentials)
CREATE TABLE IF NOT EXISTS support_security_service_identities (
    id BIGSERIAL PRIMARY KEY,
    service_code VARCHAR(64) UNIQUE NOT NULL,
    service_name VARCHAR(128) NOT NULL,
    company_id BIGINT,
    api_key_prefix VARCHAR(16) NOT NULL,
    api_key_hash VARCHAR(128) NOT NULL,
    allowed_scopes VARCHAR(512) NOT NULL,
    rate_limit_rpm INT NOT NULL DEFAULT 120,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_authenticated_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revocation_reason VARCHAR(256)
);

CREATE INDEX IF NOT EXISTS idx_sec_svc_ident_code ON support_security_service_identities(service_code);
CREATE INDEX IF NOT EXISTS idx_sec_svc_ident_hash ON support_security_service_identities(api_key_hash);
CREATE INDEX IF NOT EXISTS idx_sec_svc_ident_status ON support_security_service_identities(status);
CREATE INDEX IF NOT EXISTS idx_sec_svc_ident_company ON support_security_service_identities(company_id);

-- 2. Encryption Keys Metadata (NO raw key material stored in DB)
CREATE TABLE IF NOT EXISTS support_security_encryption_keys (
    id BIGSERIAL PRIMARY KEY,
    key_identifier VARCHAR(64) UNIQUE NOT NULL,
    algorithm VARCHAR(32) NOT NULL DEFAULT 'AES/GCM/NoPadding',
    key_length_bits INT NOT NULL DEFAULT 256,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    key_checksum VARCHAR(64) NOT NULL,
    purpose VARCHAR(64) NOT NULL,
    activated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    retained_until TIMESTAMPTZ,
    retired_at TIMESTAMPTZ,
    created_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_enc_keys_kid ON support_security_encryption_keys(key_identifier);
CREATE INDEX IF NOT EXISTS idx_sec_enc_keys_status ON support_security_encryption_keys(status);
CREATE INDEX IF NOT EXISTS idx_sec_enc_keys_purpose ON support_security_encryption_keys(purpose);

-- 3. Key Rotation History
CREATE TABLE IF NOT EXISTS support_security_key_rotation_history (
    id BIGSERIAL PRIMARY KEY,
    rotation_id VARCHAR(64) UNIQUE NOT NULL,
    key_category VARCHAR(64) NOT NULL,
    previous_key_identifier VARCHAR(64),
    new_key_identifier VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    records_migrated INT NOT NULL DEFAULT 0,
    records_failed INT NOT NULL DEFAULT 0,
    initiated_by VARCHAR(128) NOT NULL,
    initiated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    error_message TEXT
);

CREATE INDEX IF NOT EXISTS idx_sec_rot_hist_id ON support_security_key_rotation_history(rotation_id);
CREATE INDEX IF NOT EXISTS idx_sec_rot_hist_cat ON support_security_key_rotation_history(key_category);
CREATE INDEX IF NOT EXISTS idx_sec_rot_hist_status ON support_security_key_rotation_history(status);

-- 4. Webhook Security Endpoints
CREATE TABLE IF NOT EXISTS support_security_webhook_endpoints (
    id BIGSERIAL PRIMARY KEY,
    endpoint_id VARCHAR(64) UNIQUE NOT NULL,
    company_id BIGINT,
    endpoint_name VARCHAR(128) NOT NULL,
    target_url VARCHAR(512) NOT NULL,
    secret_key_identifier VARCHAR(64) NOT NULL,
    encrypted_secret_payload TEXT NOT NULL,
    signature_algorithm VARCHAR(32) NOT NULL DEFAULT 'HmacSHA256',
    signature_header VARCHAR(64) NOT NULL DEFAULT 'X-Hyrr-Signature-256',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    consecutive_failures INT NOT NULL DEFAULT 0,
    last_delivery_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sec_whk_ep_id ON support_security_webhook_endpoints(endpoint_id);
CREATE INDEX IF NOT EXISTS idx_sec_whk_ep_company ON support_security_webhook_endpoints(company_id);
CREATE INDEX IF NOT EXISTS idx_sec_whk_ep_status ON support_security_webhook_endpoints(status);

-- Seed Baseline Key Metadata & Default System Services
INSERT INTO support_security_encryption_keys (key_identifier, algorithm, key_length_bits, status, key_checksum, purpose, created_by)
VALUES 
    ('key-aes-gcm-2026-v1', 'AES/GCM/NoPadding', 256, 'ACTIVE', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'APPLICATION_DATA_ENCRYPTION', 'SYSTEM_INITIALIZATION')
ON CONFLICT (key_identifier) DO NOTHING;

INSERT INTO support_security_service_identities (service_code, service_name, company_id, api_key_prefix, api_key_hash, allowed_scopes, rate_limit_rpm, status)
VALUES
    ('SVC-BILLING-SYNC', 'Support Billing Synchronization Worker', NULL, 'hyrr_svc_bil_', '5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8', 'support:billing:read,support:billing:sync', 200, 'ACTIVE'),
    ('SVC-NOTIFICATION-DISPATCH', 'Support Notification Dispatcher Service', NULL, 'hyrr_svc_not_', '4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945', 'support:notification:send', 300, 'ACTIVE'),
    ('SVC-AUDIT-EXPORT', 'Support Audit Archive and Export Service', NULL, 'hyrr_svc_aud_', 'a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3', 'support:audit:read,support:audit:export', 60, 'ACTIVE')
ON CONFLICT (service_code) DO NOTHING;

