-- ================================================================================================
-- V220_23: Referral Notifications, Email Delivery & Lifecycle Communication Integration
-- Module 94
-- ================================================================================================

-- 1. Extend notification preferences with discrete referral and credit reward controls
ALTER TABLE notification_preferences
    ADD COLUMN IF NOT EXISTS referral_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS credit_reward_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN notification_preferences.referral_notifications_enabled IS 'Controls user reception of candidate referral submission and milestone updates';
COMMENT ON COLUMN notification_preferences.credit_reward_notifications_enabled IS 'Controls user reception of credit award issuance, hold maturation, and wallet operations';

-- 2. Audit log table tracking referral notification dispatch across discrete channels
CREATE TABLE IF NOT EXISTS referral_notification_logs (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL,
    notification_type VARCHAR(64) NOT NULL,
    recipient_user_id BIGINT NOT NULL,
    recipient_email VARCHAR(255),
    tenant_id VARCHAR(64) NOT NULL DEFAULT 'default',
    in_app_notification_id BIGINT,
    in_app_delivered BOOLEAN NOT NULL DEFAULT FALSE,
    email_message_id BIGINT,
    email_status VARCHAR(32) NOT NULL DEFAULT 'NOT_REQUESTED',
    attempt_count INT NOT NULL DEFAULT 1,
    last_error TEXT,
    idempotency_key VARCHAR(160) NOT NULL UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_notif_log_user_created ON referral_notification_logs (recipient_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ref_notif_log_event_id ON referral_notification_logs (event_id);
CREATE INDEX IF NOT EXISTS idx_ref_notif_log_tenant_type ON referral_notification_logs (tenant_id, notification_type);
CREATE UNIQUE INDEX IF NOT EXISTS idx_ref_notif_log_idempotency ON referral_notification_logs (idempotency_key);

COMMENT ON TABLE referral_notification_logs IS 'Tracks delivery outcomes across in-app and email channels for referral lifecycle events, ensuring idempotency and channel auditability';

