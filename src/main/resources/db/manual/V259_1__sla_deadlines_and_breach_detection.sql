-- =========================================================================
-- V259_1__sla_deadlines_and_breach_detection.sql
-- Module 48: First-Response, Resolution Deadline & SLA Breach Detection
-- Phase 10: SLA & Escalation Services
-- =========================================================================

CREATE TABLE IF NOT EXISTS support_ticket_sla_deadlines (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    commitment_type VARCHAR(32) NOT NULL,
    policy_id VARCHAR(64) NOT NULL,
    policy_version INT NOT NULL DEFAULT 1,
    clock_id VARCHAR(64) REFERENCES support_ticket_sla_clocks(id) ON DELETE SET NULL,
    schedule_id VARCHAR(64) REFERENCES support_business_schedules(id) ON DELETE SET NULL,
    schedule_timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    target_minutes BIGINT NOT NULL,
    business_hours_only BOOLEAN NOT NULL DEFAULT true,
    calculated_deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    actual_completion_at TIMESTAMP WITH TIME ZONE,
    breached_at TIMESTAMP WITH TIME ZONE,
    evaluated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    business_minutes_accumulated BIGINT NOT NULL DEFAULT 0,
    remaining_business_minutes BIGINT NOT NULL DEFAULT 0,
    overdue_minutes BIGINT NOT NULL DEFAULT 0,
    recalculation_count INT NOT NULL DEFAULT 0,
    last_recalculation_reason VARCHAR(256),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS support_sla_breach_records (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    commitment_type VARCHAR(32) NOT NULL,
    deadline_id VARCHAR(64) REFERENCES support_ticket_sla_deadlines(id) ON DELETE CASCADE,
    deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    breach_confirmed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actual_completion_at TIMESTAMP WITH TIME ZONE,
    policy_id VARCHAR(64) NOT NULL,
    policy_version INT NOT NULL DEFAULT 1,
    schedule_id VARCHAR(64),
    target_minutes BIGINT NOT NULL,
    business_minutes_accumulated_at_breach BIGINT NOT NULL DEFAULT 0,
    overdue_minutes BIGINT NOT NULL DEFAULT 0,
    breach_reason VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'CONFIRMED',
    evaluated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_EVALUATOR',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sla_breach_occurrence UNIQUE (ticket_reference, commitment_type, breach_reason)
);

CREATE TABLE IF NOT EXISTS support_sla_deadline_history (
    id VARCHAR(64) PRIMARY KEY,
    deadline_id VARCHAR(64) NOT NULL REFERENCES support_ticket_sla_deadlines(id) ON DELETE CASCADE,
    previous_deadline TIMESTAMP WITH TIME ZONE,
    new_deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    recalculation_reason VARCHAR(256) NOT NULL,
    trigger_event VARCHAR(64) NOT NULL,
    recalculated_by VARCHAR(128) NOT NULL,
    recalculated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sla_dl_ticket ON support_ticket_sla_deadlines(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sla_dl_status ON support_ticket_sla_deadlines(status);
CREATE INDEX IF NOT EXISTS idx_sla_dl_type ON support_ticket_sla_deadlines(commitment_type);
CREATE INDEX IF NOT EXISTS idx_sla_dl_deadline ON support_ticket_sla_deadlines(calculated_deadline);
CREATE INDEX IF NOT EXISTS idx_sla_dl_policy ON support_ticket_sla_deadlines(policy_id);

CREATE INDEX IF NOT EXISTS idx_sla_brch_ticket ON support_sla_breach_records(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sla_brch_status ON support_sla_breach_records(status);
CREATE INDEX IF NOT EXISTS idx_sla_brch_type ON support_sla_breach_records(commitment_type);
CREATE INDEX IF NOT EXISTS idx_sla_brch_time ON support_sla_breach_records(breach_confirmed_at);

CREATE INDEX IF NOT EXISTS idx_sla_dl_hist_dl ON support_sla_deadline_history(deadline_id);

