-- ===================================================================================
-- V62_7__consent_data_export_deletion_and_retention.sql
-- Module 16: Consent Management, Personal Data Access, Export, Correction,
-- Deletion, and Retention Policies
-- ===================================================================================

-- 1. User Consents Table (Current state of user consents)
CREATE TABLE IF NOT EXISTS user_consents (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    consent_type        VARCHAR(64) NOT NULL,
    status              VARCHAR(32) NOT NULL DEFAULT 'GRANTED',
    policy_version      VARCHAR(32) NOT NULL DEFAULT '1.0',
    created_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_consents_user_type UNIQUE (user_id, consent_type)
);

CREATE INDEX IF NOT EXISTS idx_user_consents_user_id ON user_consents(user_id);
CREATE INDEX IF NOT EXISTS idx_user_consents_type ON user_consents(consent_type);

-- 2. User Consent History Table (Immutable audit trail of consent events)
CREATE TABLE IF NOT EXISTS user_consent_history (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    consent_type        VARCHAR(64) NOT NULL,
    action              VARCHAR(32) NOT NULL,
    policy_version      VARCHAR(32) NOT NULL DEFAULT '1.0',
    source              VARCHAR(64) DEFAULT 'WEB_SETTINGS',
    ip_address          VARCHAR(64),
    user_agent          VARCHAR(255),
    created_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_consent_history_user_id ON user_consent_history(user_id);
CREATE INDEX IF NOT EXISTS idx_user_consent_history_created_at ON user_consent_history(created_at);

-- 3. User Data Export Requests Table
CREATE TABLE IF NOT EXISTS user_data_export_requests (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status              VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    export_format       VARCHAR(16) NOT NULL DEFAULT 'JSON',
    download_token      VARCHAR(128) UNIQUE,
    file_path           VARCHAR(500),
    file_size_bytes     BIGINT,
    expires_at          TIMESTAMP WITHOUT TIME ZONE,
    failure_reason      VARCHAR(500),
    created_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at        TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_user_data_export_user_id ON user_data_export_requests(user_id);
CREATE INDEX IF NOT EXISTS idx_user_data_export_token ON user_data_export_requests(download_token);
CREATE INDEX IF NOT EXISTS idx_user_data_export_status ON user_data_export_requests(status);

-- 4. User Deletion Requests Table
CREATE TABLE IF NOT EXISTS user_deletion_requests (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status              VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    reason              VARCHAR(500),
    blocker_reason      VARCHAR(500),
    grace_period_ends_at TIMESTAMP WITHOUT TIME ZONE,
    confirmed_at        TIMESTAMP WITHOUT TIME ZONE,
    completed_at        TIMESTAMP WITHOUT TIME ZONE,
    created_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_deletion_user_id ON user_deletion_requests(user_id);
CREATE INDEX IF NOT EXISTS idx_user_deletion_status ON user_deletion_requests(status);

-- 5. User Correction Requests Table
CREATE TABLE IF NOT EXISTS user_correction_requests (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    field_name          VARCHAR(100) NOT NULL,
    current_value       TEXT,
    requested_value     TEXT NOT NULL,
    reason              VARCHAR(500),
    status              VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    review_notes        VARCHAR(500),
    created_at          TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at         TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_user_correction_user_id ON user_correction_requests(user_id);
CREATE INDEX IF NOT EXISTS idx_user_correction_status ON user_correction_requests(status);
