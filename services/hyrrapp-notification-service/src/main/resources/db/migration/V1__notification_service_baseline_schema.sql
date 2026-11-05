-- =============================================================================
-- Module 12: Notification Service Baseline Schema (V1)
-- Service Owner: hyrrapp-notification-service
-- Database Boundary: Isolated Notification Service Database
-- =============================================================================

CREATE TABLE IF NOT EXISTS notification_events (
    id BIGSERIAL PRIMARY KEY,
    recipient_email VARCHAR(255) NOT NULL,
    user_id BIGINT,
    tenant_id BIGINT,
    title VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    channel VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    retry_count INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_notif_recipient ON notification_events(recipient_email);
CREATE INDEX IF NOT EXISTS idx_notif_tenant ON notification_events(tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_status ON notification_events(status);

CREATE TABLE IF NOT EXISTS webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT,
    destination_url VARCHAR(1024) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(50) NOT NULL,
    attempts INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_webhook_tenant ON webhook_deliveries(tenant_id);
CREATE INDEX IF NOT EXISTS idx_webhook_status ON webhook_deliveries(status);

CREATE TABLE IF NOT EXISTS notification_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    event_type VARCHAR(100),
    event_version INT DEFAULT 1,
    topic VARCHAR(200),
    partition_id INT,
    kafka_offset BIGINT,
    message_key VARCHAR(255),
    aggregate_id VARCHAR(255),
    aggregate_version BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RECEIVED',
    attempt_count INT DEFAULT 1,
    processing_started_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_until TIMESTAMP WITHOUT TIME ZONE,
    last_error TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notif_inbox_event_consumer UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_notif_inbox_event ON notification_consumer_inbox (event_id);
CREATE INDEX IF NOT EXISTS idx_notif_inbox_consumer_status ON notification_consumer_inbox (consumer_name, status);
CREATE INDEX IF NOT EXISTS idx_notif_inbox_agg_seq ON notification_consumer_inbox (consumer_name, aggregate_id, aggregate_version);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(255),
    type VARCHAR(50) NOT NULL,
    channel VARCHAR(50) NOT NULL DEFAULT 'IN_APP',
    lifecycle_status VARCHAR(30) NOT NULL DEFAULT 'ACCEPTED',
    title VARCHAR(200) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UNREAD',
    related_resource_type VARCHAR(50),
    related_resource_id BIGINT,
    idempotency_key VARCHAR(255) UNIQUE,
    source_event_id VARCHAR(128),
    correlation_id VARCHAR(64),
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_notifications_user_id ON notifications (user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_tenant_id ON notifications (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications (user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_notifications_user_status_created ON notifications (user_id, status, created_at);
CREATE INDEX IF NOT EXISTS idx_notifications_lifecycle ON notifications (lifecycle_status);

CREATE TABLE IF NOT EXISTS notification_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    user_email VARCHAR(255),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_status_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    general_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    verification_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    deadline_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    calendar_event_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    calendar_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    calendar_reminder_lead_time_minutes INT NOT NULL DEFAULT 15,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_notification_pref_user_id ON notification_preferences (user_id);

CREATE TABLE IF NOT EXISTS notification_delivery_records (
    id BIGSERIAL PRIMARY KEY,
    notification_id BIGINT,
    user_id BIGINT,
    recipient_email VARCHAR(255),
    channel VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    subject VARCHAR(300),
    email_type VARCHAR(60),
    provider_message_id VARCHAR(100),
    attempt_count INT NOT NULL DEFAULT 1,
    failure_reason VARCHAR(1000),
    idempotency_key VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at TIMESTAMP WITHOUT TIME ZONE,
    failed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_deliv_rec_user_id ON notification_delivery_records (user_id);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_status ON notification_delivery_records (status);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_channel ON notification_delivery_records (channel);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_created ON notification_delivery_records (created_at);

