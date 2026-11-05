-- Module 32: Notification Policy Explainability, Feedback & Delivery Quality Monitoring

CREATE TABLE IF NOT EXISTS notification_decision_audits (
    id BIGSERIAL PRIMARY KEY,
    decision_id VARCHAR(80) NOT NULL UNIQUE,
    notification_id BIGINT,
    tenant_id BIGINT,
    user_id BIGINT,
    event_type VARCHAR(80),
    outcome VARCHAR(40) NOT NULL,
    effective_priority VARCHAR(20) NOT NULL,
    selected_channels VARCHAR(255),
    suppressed_channels VARCHAR(2000),
    deferred_channels VARCHAR(1000),
    reason_codes VARCHAR(1000),
    primary_reason_code VARCHAR(60),
    explanation VARCHAR(2000),
    matched_policy_key VARCHAR(100),
    matched_policy_version INT,
    correlation_id VARCHAR(120),
    idempotency_key VARCHAR(255),
    fallback_applied BOOLEAN DEFAULT FALSE,
    dry_run BOOLEAN DEFAULT FALSE,
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_tenant_outcome ON notification_decision_audits (tenant_id, outcome);
CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_user ON notification_decision_audits (user_id);
CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_notification ON notification_decision_audits (notification_id);
CREATE INDEX IF NOT EXISTS idx_notif_dec_audit_evaluated_at ON notification_decision_audits (evaluated_at);

CREATE TABLE IF NOT EXISTS notification_feedbacks (
    id BIGSERIAL PRIMARY KEY,
    notification_id BIGINT NOT NULL,
    tenant_id BIGINT,
    user_id BIGINT NOT NULL,
    feedback_type VARCHAR(40) NOT NULL,
    comment VARCHAR(500),
    status VARCHAR(40) NOT NULL DEFAULT 'SUBMITTED',
    correlation_id VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notif_feedback_notif_user UNIQUE (notification_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_notif_feedback_tenant_type ON notification_feedbacks (tenant_id, feedback_type);
CREATE INDEX IF NOT EXISTS idx_notif_feedback_user ON notification_feedbacks (user_id);
CREATE INDEX IF NOT EXISTS idx_notif_feedback_notification ON notification_feedbacks (notification_id);

