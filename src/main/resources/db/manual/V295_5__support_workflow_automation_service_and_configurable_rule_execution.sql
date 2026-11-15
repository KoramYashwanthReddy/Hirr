-- V295_5__support_workflow_automation_service_and_configurable_rule_execution.sql
-- HirrApp Module 91: Support Workflow Automation Service & Configurable Rule Execution
-- Phase 19: Automation, Notifications & Integrations

-- 1. Automation Rules Definition
CREATE TABLE IF NOT EXISTS aut_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(64) UNIQUE NOT NULL,
    company_id VARCHAR(64) NOT NULL DEFAULT 'ALL',
    name VARCHAR(255) NOT NULL,
    description TEXT,
    business_purpose TEXT,
    trigger_type VARCHAR(64) NOT NULL,
    priority INT NOT NULL DEFAULT 50,
    conflict_policy VARCHAR(64) NOT NULL DEFAULT 'STOP_AFTER_FIRST_MATCH',
    execution_mode VARCHAR(64) NOT NULL DEFAULT 'AUTOMATIC',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    current_version INT NOT NULL DEFAULT 1,
    requires_approval BOOLEAN NOT NULL DEFAULT FALSE,
    conditions_json TEXT NOT NULL DEFAULT '{}',
    actions_json TEXT NOT NULL DEFAULT '[]',
    created_by_id BIGINT NOT NULL,
    created_by_name VARCHAR(128) NOT NULL,
    updated_by_id BIGINT,
    updated_by_name VARCHAR(128),
    published_by_id BIGINT,
    published_by_name VARCHAR(128),
    published_at TIMESTAMP,
    effective_from TIMESTAMP,
    effective_to TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_aut_rules_company ON aut_rules(company_id);
CREATE INDEX IF NOT EXISTS idx_aut_rules_status ON aut_rules(status);
CREATE INDEX IF NOT EXISTS idx_aut_rules_trigger ON aut_rules(trigger_type);
CREATE INDEX IF NOT EXISTS idx_aut_rules_priority ON aut_rules(priority);

-- 2. Immutable Rule Versions
CREATE TABLE IF NOT EXISTS aut_rule_versions (
    id BIGSERIAL PRIMARY KEY,
    version_id VARCHAR(64) UNIQUE NOT NULL,
    rule_id VARCHAR(64) NOT NULL REFERENCES aut_rules(rule_id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    trigger_type VARCHAR(64) NOT NULL,
    conditions_json TEXT NOT NULL,
    actions_json TEXT NOT NULL,
    conflict_policy VARCHAR(64) NOT NULL,
    published_by_id BIGINT NOT NULL,
    published_by_name VARCHAR(128) NOT NULL,
    published_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changelog_summary TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_aut_rule_version UNIQUE (rule_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_aut_versions_rule ON aut_rule_versions(rule_id);
CREATE INDEX IF NOT EXISTS idx_aut_versions_number ON aut_rule_versions(rule_id, version_number);

-- 3. Rule Approval History
CREATE TABLE IF NOT EXISTS aut_rule_approvals (
    id BIGSERIAL PRIMARY KEY,
    approval_id VARCHAR(64) UNIQUE NOT NULL,
    rule_id VARCHAR(64) NOT NULL REFERENCES aut_rules(rule_id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    decision VARCHAR(32) NOT NULL, -- APPROVED, REJECTED
    approver_id BIGINT NOT NULL,
    approver_name VARCHAR(128) NOT NULL,
    comments TEXT,
    decided_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_aut_approvals_rule ON aut_rule_approvals(rule_id);

-- 4. Automation Executions Ledger
CREATE TABLE IF NOT EXISTS aut_executions (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(64) UNIQUE NOT NULL,
    rule_id VARCHAR(64) NOT NULL REFERENCES aut_rules(rule_id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    version_id VARCHAR(64),
    trigger_type VARCHAR(64) NOT NULL,
    event_id VARCHAR(128),
    target_entity_type VARCHAR(64) NOT NULL DEFAULT 'TICKET',
    target_entity_reference VARCHAR(128) NOT NULL,
    company_id VARCHAR(64) NOT NULL,
    execution_mode VARCHAR(32) NOT NULL DEFAULT 'AUTOMATIC',
    evaluation_outcome VARCHAR(32) NOT NULL, -- MATCHED, NOT_MATCHED, INVALID_CONTEXT, SKIPPED, EVALUATION_FAILED
    overall_outcome VARCHAR(32) NOT NULL, -- COMPLETED, COMPLETED_WITH_ERRORS, FAILED, SKIPPED, DRY_RUN_COMPLETED
    start_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completion_time TIMESTAMP,
    duration_ms BIGINT,
    failure_category VARCHAR(64),
    failure_summary TEXT,
    correlation_id VARCHAR(128),
    actor_id BIGINT,
    actor_name VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_aut_exec_rule ON aut_executions(rule_id);
CREATE INDEX IF NOT EXISTS idx_aut_exec_target ON aut_executions(target_entity_reference);
CREATE INDEX IF NOT EXISTS idx_aut_exec_company ON aut_executions(company_id);
CREATE INDEX IF NOT EXISTS idx_aut_exec_outcome ON aut_executions(overall_outcome);
CREATE INDEX IF NOT EXISTS idx_aut_exec_created ON aut_executions(created_at);

-- 5. Action Executions Detail Ledger
CREATE TABLE IF NOT EXISTS aut_action_executions (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(64) NOT NULL REFERENCES aut_executions(execution_id) ON DELETE CASCADE,
    action_order INT NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    parameters_json TEXT,
    validation_outcome VARCHAR(32) NOT NULL, -- PASSED, FAILED
    execution_outcome VARCHAR(32) NOT NULL, -- SUCCESS, FAILED, SKIPPED
    result_summary TEXT,
    error_details TEXT,
    start_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completion_time TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_aut_action_exec ON aut_action_executions(execution_id);

-- 6. Audit Events Ledger
CREATE TABLE IF NOT EXISTS aut_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    rule_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(128) NOT NULL,
    summary TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_aut_audit_rule ON aut_audit_events(rule_id);
CREATE INDEX IF NOT EXISTS idx_aut_audit_created ON aut_audit_events(created_at);

-- Baseline Seed Data
INSERT INTO aut_rules (
    rule_id, company_id, name, description, business_purpose, trigger_type, priority,
    conflict_policy, execution_mode, status, current_version, requires_approval,
    conditions_json, actions_json, created_by_id, created_by_name,
    published_by_id, published_by_name, published_at
) VALUES (
    'AUT-RULE-URGENT-TRIAGE', 'ALL',
    'High-Urgency Ticket Priority Auto-Escalation',
    'Automatically marks ticket priority to URGENT and tags technical-escalation when reported urgency is CRITICAL.',
    'Ensure critical operational tickets receive immediate priority routing.',
    'TICKET_CREATED', 10, 'STOP_AFTER_FIRST_MATCH', 'AUTOMATIC', 'PUBLISHED', 1, FALSE,
    '{"operator":"AND","children":[{"field":"ticket.urgency","operator":"EQUALS","value":"CRITICAL"}]}',
    '[{"actionType":"CHANGE_PRIORITY","parameters":{"priority":"URGENT","overrideReason":"Automated critical urgency escalation"}},{"actionType":"ADD_TAG","parameters":{"tag":"urgent-triage"}}]',
    1, 'System Administrator', 1, 'System Administrator', CURRENT_TIMESTAMP
) ON CONFLICT (rule_id) DO NOTHING;

INSERT INTO aut_rule_versions (
    version_id, rule_id, version_number, trigger_type, conditions_json, actions_json,
    conflict_policy, published_by_id, published_by_name, published_at, changelog_summary
) VALUES (
    'VER-AUT-RULE-URGENT-TRIAGE-1', 'AUT-RULE-URGENT-TRIAGE', 1, 'TICKET_CREATED',
    '{"operator":"AND","children":[{"field":"ticket.urgency","operator":"EQUALS","value":"CRITICAL"}]}',
    '[{"actionType":"CHANGE_PRIORITY","parameters":{"priority":"URGENT","overrideReason":"Automated critical urgency escalation"}},{"actionType":"ADD_TAG","parameters":{"tag":"urgent-triage"}}]',
    'STOP_AFTER_FIRST_MATCH', 1, 'System Administrator', CURRENT_TIMESTAMP, 'Initial baseline published version'
) ON CONFLICT (version_id) DO NOTHING;

