-- =========================================================================
-- Module 45: Tenant-Specific Notification Configuration, Policy Isolation & Safe Customization
-- =========================================================================

CREATE TABLE IF NOT EXISTS notification_tenant_configurations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL UNIQUE,
    revision BIGINT NOT NULL DEFAULT 1,
    schema_version VARCHAR(20) NOT NULL DEFAULT '1.0',
    default_locale VARCHAR(10),
    reminder_lead_time_minutes INT,
    sender_display_name VARCHAR(100),
    reply_to_email VARCHAR(255),
    logo_url VARCHAR(500),
    primary_brand_color_hex VARCHAR(10),
    email_channel_enabled BOOLEAN,
    in_app_channel_enabled BOOLEAN,
    sms_channel_enabled BOOLEAN,
    webhook_channel_enabled BOOLEAN,
    quiet_hours_enabled BOOLEAN,
    quiet_hours_start VARCHAR(10),
    quiet_hours_end VARCHAR(10),
    timezone VARCHAR(60),
    digest_frequency VARCHAR(20),
    permitted_categories VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    change_reason VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_notif_tenant_cfg_tenant ON notification_tenant_configurations (tenant_id);

CREATE TABLE IF NOT EXISTS notification_tenant_configuration_audits (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    previous_state_json TEXT,
    new_state_json TEXT,
    reason VARCHAR(500),
    revision BIGINT,
    correlation_id VARCHAR(120),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_tca_tenant ON notification_tenant_configuration_audits (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_tca_timestamp ON notification_tenant_configuration_audits (timestamp);

