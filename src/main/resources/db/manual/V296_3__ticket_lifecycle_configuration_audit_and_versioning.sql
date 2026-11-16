ALTER TABLE support_ticket_status_definitions
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE support_ticket_allowed_transitions
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS support_ticket_lifecycle_config_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(36) NOT NULL UNIQUE,
    configuration_type VARCHAR(32) NOT NULL,
    configuration_key VARCHAR(64) NOT NULL,
    action VARCHAR(32) NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(255) NOT NULL,
    change_reason VARCHAR(500) NOT NULL,
    previous_configuration TEXT,
    new_configuration TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_st_lifecycle_audit_time
    ON support_ticket_lifecycle_config_audits(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_lifecycle_audit_key
    ON support_ticket_lifecycle_config_audits(configuration_type, configuration_key, created_at DESC);
