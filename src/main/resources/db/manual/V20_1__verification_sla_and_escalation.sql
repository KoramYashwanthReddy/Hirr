-- Module 20: Verification Escalation, SLA & Deadline Management
-- PostgreSQL 18.4 Idempotent Migration DDL

BEGIN;

CREATE TABLE IF NOT EXISTS verification_sla_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    target_priority VARCHAR(30) NOT NULL DEFAULT 'DEFAULT',
    target_duration_hours INT NOT NULL DEFAULT 48,
    duration_type VARCHAR(30) NOT NULL DEFAULT 'CALENDAR_HOURS',
    reminder_threshold_hours INT NOT NULL DEFAULT 12,
    escalation_threshold_hours INT NOT NULL DEFAULT 0,
    escalation_action VARCHAR(100) DEFAULT 'NOTIFY_REVIEWER_AND_LEAD',
    business_hours_start INT NOT NULL DEFAULT 9,
    business_hours_end INT NOT NULL DEFAULT 18,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sla_policy_key ON verification_sla_policies (policy_key);
CREATE INDEX IF NOT EXISTS idx_sla_policy_priority ON verification_sla_policies (target_priority);
CREATE INDEX IF NOT EXISTS idx_sla_policy_active ON verification_sla_policies (is_active);

CREATE TABLE IF NOT EXISTS verification_case_sla_trackers (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL UNIQUE,
    policy_id BIGINT,
    sla_start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sla_deadline TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ON_TRACK',
    escalation_level VARCHAR(30) NOT NULL DEFAULT 'NONE',
    reminder_sent BOOLEAN NOT NULL DEFAULT FALSE,
    reminder_sent_at TIMESTAMP WITHOUT TIME ZONE,
    is_escalated BOOLEAN NOT NULL DEFAULT FALSE,
    escalated_at TIMESTAMP WITHOUT TIME ZONE,
    is_paused BOOLEAN NOT NULL DEFAULT FALSE,
    paused_at TIMESTAMP WITHOUT TIME ZONE,
    total_paused_duration_minutes BIGINT NOT NULL DEFAULT 0,
    actual_completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_case_sla_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE,
    CONSTRAINT fk_case_sla_policy FOREIGN KEY (policy_id) REFERENCES verification_sla_policies(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_case_sla_case_id ON verification_case_sla_trackers (verification_case_id);
CREATE INDEX IF NOT EXISTS idx_case_sla_status ON verification_case_sla_trackers (status);
CREATE INDEX IF NOT EXISTS idx_case_sla_deadline ON verification_case_sla_trackers (sla_deadline);
CREATE INDEX IF NOT EXISTS idx_case_sla_escalation ON verification_case_sla_trackers (escalation_level);
CREATE INDEX IF NOT EXISTS idx_case_sla_reminder ON verification_case_sla_trackers (reminder_sent);

CREATE TABLE IF NOT EXISTS verification_escalation_history (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    escalation_level VARCHAR(30) NOT NULL,
    trigger_type VARCHAR(30) NOT NULL,
    actor_email VARCHAR(120) NOT NULL,
    actor_user_id BIGINT,
    reason TEXT,
    previous_reviewer_email VARCHAR(120),
    new_reviewer_email VARCHAR(120),
    action_taken VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_esc_hist_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_verif_esc_case_id ON verification_escalation_history (verification_case_id);
CREATE INDEX IF NOT EXISTS idx_verif_esc_level ON verification_escalation_history (escalation_level);
CREATE INDEX IF NOT EXISTS idx_verif_esc_created ON verification_escalation_history (created_at DESC);

COMMIT;
