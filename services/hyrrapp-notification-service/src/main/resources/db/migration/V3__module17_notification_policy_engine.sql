-- =============================================================================
-- Module 17: Notification Policy Service, Recipient Rules, Priority Management
--            & Versioned Configuration Schema (V3)
-- =============================================================================

ALTER TABLE notifications ADD COLUMN IF NOT EXISTS priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL';
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS policy_key VARCHAR(100);
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS policy_version INT;

CREATE TABLE IF NOT EXISTS notification_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    scope_type VARCHAR(40) NOT NULL,
    tenant_id BIGINT,
    target_purpose VARCHAR(60),
    target_notification_type VARCHAR(60),
    precedence INT NOT NULL DEFAULT 100,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    active_version_number INT,
    latest_version_number INT NOT NULL DEFAULT 1,
    action_outcome VARCHAR(30) NOT NULL DEFAULT 'ALLOW',
    assigned_priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    min_priority VARCHAR(20),
    max_priority VARCHAR(20),
    allowed_channels_csv VARCHAR(200) NOT NULL DEFAULT 'IN_APP,EMAIL,WEBSOCKET',
    eligible_recipient_categories_csv VARCHAR(300) NOT NULL DEFAULT 'ANY',
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(120),
    updated_by VARCHAR(120),
    activated_by VARCHAR(120),
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    lock_version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_notif_policy_status_scope ON notification_policies (status, scope_type);
CREATE INDEX IF NOT EXISTS idx_notif_policy_tenant ON notification_policies (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_notif_policy_type ON notification_policies (target_notification_type, status);
CREATE INDEX IF NOT EXISTS idx_notif_policy_purpose ON notification_policies (target_purpose, status);

CREATE TABLE IF NOT EXISTS notification_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL,
    policy_key VARCHAR(100) NOT NULL,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    scope_type VARCHAR(40) NOT NULL,
    tenant_id BIGINT,
    target_purpose VARCHAR(60),
    target_notification_type VARCHAR(60),
    precedence INT NOT NULL,
    action_outcome VARCHAR(30) NOT NULL,
    assigned_priority VARCHAR(20) NOT NULL,
    min_priority VARCHAR(20),
    max_priority VARCHAR(20),
    allowed_channels_csv VARCHAR(200) NOT NULL,
    eligible_recipient_categories_csv VARCHAR(300) NOT NULL,
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    change_reason VARCHAR(500),
    restored_from_version INT,
    actor_id VARCHAR(120),
    actor_role VARCHAR(60),
    correlation_id VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_notif_policy_ver UNIQUE (policy_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_notif_policy_ver_key ON notification_policy_versions (policy_key, version_number);
CREATE INDEX IF NOT EXISTS idx_notif_policy_ver_status ON notification_policy_versions (policy_id, status);

