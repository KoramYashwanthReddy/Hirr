-- V107_1__recruitment_notifications_background_jobs_and_retries.sql
-- Module 34: Recruitment Notifications, Background Jobs & Retry Operations

-- 1. Recruitment Notification Delivery Attempts Tracking Table
CREATE TABLE IF NOT EXISTS recruitment_notification_deliveries (
    id BIGSERIAL PRIMARY KEY,
    delivery_ref VARCHAR(64) NOT NULL UNIQUE,
    notification_id BIGINT,
    recipient_user_id BIGINT NOT NULL,
    recipient_email VARCHAR(120) NOT NULL,
    tenant_id BIGINT NOT NULL,
    notification_type VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 5,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    provider_message_id VARCHAR(128),
    error_category VARCHAR(64),
    failure_reason VARCHAR(1000),
    idempotency_key VARCHAR(150) UNIQUE,
    correlation_id VARCHAR(64),
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    payload TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    delivered_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_tenant_status
    ON recruitment_notification_deliveries (tenant_id, status);

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_recipient
    ON recruitment_notification_deliveries (recipient_user_id, status);

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_retry
    ON recruitment_notification_deliveries (status, next_retry_at);

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_correlation
    ON recruitment_notification_deliveries (correlation_id);


-- 2. Performance Indexes for Background Jobs Engine (if not already existing)
CREATE INDEX IF NOT EXISTS idx_bg_jobs_tenant_status_sched
    ON background_jobs (tenant_id, status, scheduled_at);

