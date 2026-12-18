-- Phase 2 canonical MFA relations. Apply only after live catalog/Flyway reconciliation.
CREATE TABLE authenticators (
    id BIGSERIAL PRIMARY KEY,
    credential_ref UUID NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    factor_type VARCHAR(16) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    webauthn_credential_id BYTEA,
    public_key_cose BYTEA,
    signature_counter BIGINT NOT NULL DEFAULT 0,
    aaguid UUID,
    transports TEXT[],
    backup_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    backup_state BOOLEAN NOT NULL DEFAULT FALSE,
    rp_id VARCHAR(253),
    totp_secret_ciphertext BYTEA,
    encryption_key_id VARCHAR(100),
    totp_last_accepted_counter BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    replaced_by_id BIGINT REFERENCES authenticators(id),
    CONSTRAINT uk_authenticators_credential_ref UNIQUE (credential_ref),
    CONSTRAINT uk_authenticators_webauthn_credential UNIQUE (webauthn_credential_id),
    CONSTRAINT chk_authenticators_factor CHECK (factor_type IN ('WEBAUTHN','TOTP')),
    CONSTRAINT chk_authenticators_status CHECK (status IN ('PENDING','ACTIVE','REVOKED')),
    CONSTRAINT chk_authenticators_counters CHECK (signature_counter >= 0 AND totp_last_accepted_counter >= 0),
    CONSTRAINT chk_authenticators_factor_material CHECK (
        (factor_type='WEBAUTHN' AND webauthn_credential_id IS NOT NULL AND public_key_cose IS NOT NULL
            AND totp_secret_ciphertext IS NULL)
        OR (factor_type='TOTP' AND webauthn_credential_id IS NULL AND public_key_cose IS NULL
            AND ((status='REVOKED' AND totp_secret_ciphertext IS NULL)
                OR (status IN ('PENDING','ACTIVE') AND totp_secret_ciphertext IS NOT NULL)))
    )
);
CREATE INDEX idx_authenticators_user_status_type
    ON authenticators(user_id,status,factor_type);
CREATE INDEX idx_authenticators_active_user
    ON authenticators(user_id) WHERE status='ACTIVE';

CREATE TABLE auth_recovery_codes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    set_id UUID NOT NULL,
    code_hash BYTEA NOT NULL,
    hash_key_version SMALLINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    consumed_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    replaced_by_set_id UUID,
    CONSTRAINT uk_auth_recovery_codes_set_hash UNIQUE (user_id,set_id,code_hash),
    CONSTRAINT chk_auth_recovery_codes_hash_version CHECK (hash_key_version > 0),
    CONSTRAINT chk_auth_recovery_codes_state CHECK (consumed_at IS NULL OR revoked_at IS NULL)
);
CREATE INDEX idx_auth_recovery_codes_set_consumption
    ON auth_recovery_codes(user_id,set_id,consumed_at);
CREATE INDEX idx_auth_recovery_codes_unused
    ON auth_recovery_codes(user_id,created_at) WHERE consumed_at IS NULL AND revoked_at IS NULL;
