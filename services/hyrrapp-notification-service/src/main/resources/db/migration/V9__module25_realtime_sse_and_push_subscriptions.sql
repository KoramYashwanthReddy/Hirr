-- Module 25: Real-Time Notification Service, Server-Sent Events, Browser Push & Cross-Device Synchronization

CREATE TABLE IF NOT EXISTS notification_push_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT,
    endpoint VARCHAR(1024) NOT NULL,
    p256dh_key VARCHAR(255) NOT NULL,
    auth_key VARCHAR(255) NOT NULL,
    user_agent VARCHAR(512),
    device_type VARCHAR(64) DEFAULT 'DESKTOP',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    last_delivery_attempt_at TIMESTAMP WITH TIME ZONE,
    last_delivery_status VARCHAR(32),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_push_sub_user_endpoint UNIQUE (user_id, endpoint)
);

CREATE INDEX IF NOT EXISTS idx_push_sub_user_tenant_status ON notification_push_subscriptions(user_id, tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_push_sub_endpoint ON notification_push_subscriptions(endpoint);
CREATE INDEX IF NOT EXISTS idx_push_sub_status ON notification_push_subscriptions(status);

