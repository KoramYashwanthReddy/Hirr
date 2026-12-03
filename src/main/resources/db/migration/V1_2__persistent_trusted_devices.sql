CREATE TABLE IF NOT EXISTS auth_trusted_devices (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    device_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    last_used_at TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_auth_trusted_devices_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_auth_trusted_devices_token_hash UNIQUE (token_hash)
);

CREATE INDEX IF NOT EXISTS idx_auth_trusted_devices_user_expiry ON auth_trusted_devices(user_id, expires_at);
CREATE INDEX IF NOT EXISTS idx_auth_trusted_devices_expiry ON auth_trusted_devices(expires_at);
