-- Module 23: Notification Inbox, Preferences, Quiet Hours, Timezone & Digest Management

ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_start VARCHAR(10) DEFAULT '22:00';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS quiet_hours_end VARCHAR(10) DEFAULT '08:00';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS timezone VARCHAR(60) DEFAULT 'UTC';
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS digest_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS digest_frequency VARCHAR(20) DEFAULT 'DAILY';

-- Indexes for Inbox Filtering by Type, Status and Category
CREATE INDEX IF NOT EXISTS idx_notifications_user_type_created
    ON notifications (user_id, type, created_at);

CREATE INDEX IF NOT EXISTS idx_notifications_user_status_type
    ON notifications (user_id, status, type, created_at);

-- Digest Batch and Item tables
CREATE TABLE IF NOT EXISTS notification_digest_batches (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT,
    recipient_email VARCHAR(255) NOT NULL,
    batch_key VARCHAR(150) NOT NULL UNIQUE,
    frequency VARCHAR(30) NOT NULL DEFAULT 'DAILY',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    item_count INT NOT NULL DEFAULT 0,
    window_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    window_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    delivery_record_id BIGINT,
    error_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_digest_batch_user_created ON notification_digest_batches (user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_digest_batch_status ON notification_digest_batches (status);

CREATE TABLE IF NOT EXISTS notification_digest_items (
    id BIGSERIAL PRIMARY KEY,
    batch_id BIGINT NOT NULL REFERENCES notification_digest_batches(id) ON DELETE CASCADE,
    notification_id BIGINT NOT NULL UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_digest_items_batch ON notification_digest_items (batch_id);
CREATE INDEX IF NOT EXISTS idx_digest_items_notif ON notification_digest_items (notification_id);
