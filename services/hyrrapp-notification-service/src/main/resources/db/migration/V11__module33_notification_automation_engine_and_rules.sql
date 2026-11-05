-- Module 33: Notification Automation Engine, Event Triggers, Rule Builder & Scheduled Workflows

CREATE TABLE IF NOT EXISTS notification_automation_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_key VARCHAR(64) NOT NULL UNIQUE,
    rule_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    tenant_id BIGINT,
    trigger_type VARCHAR(80) NOT NULL,
    trigger_event_type VARCHAR(100),
    conditions_json TEXT NOT NULL,
    actions_json TEXT NOT NULL,
    execution_mode VARCHAR(40) NOT NULL DEFAULT 'SYNCHRONOUS',
    cron_expression VARCHAR(100),
    schedule_delay_seconds INT DEFAULT 0,
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_auto_rule_tenant_trigger ON notification_automation_rules (tenant_id, trigger_event_type, status);
CREATE INDEX IF NOT EXISTS idx_notif_auto_rule_key ON notification_automation_rules (rule_key);
CREATE INDEX IF NOT EXISTS idx_notif_auto_rule_status ON notification_automation_rules (status);

CREATE TABLE IF NOT EXISTS notification_automation_executions (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(80) NOT NULL UNIQUE,
    rule_id BIGINT NOT NULL,
    rule_key VARCHAR(64) NOT NULL,
    rule_version INT NOT NULL,
    tenant_id BIGINT,
    trigger_event_id VARCHAR(128),
    trigger_event_type VARCHAR(100),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    scheduled_time TIMESTAMP WITHOUT TIME ZONE,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    attempt_count INT NOT NULL DEFAULT 1,
    correlation_id VARCHAR(120),
    idempotency_key VARCHAR(255) UNIQUE,
    failure_reason VARCHAR(1000),
    actions_executed_count INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_rule_status ON notification_automation_executions (rule_id, status);
CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_tenant_status ON notification_automation_executions (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_idempotency ON notification_automation_executions (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_notif_auto_exec_created ON notification_automation_executions (created_at);

