-- V295_53__support_automation_rules_event_workflows_intelligent_escalation.sql
-- HirrApp Module 139: Support Automation Rules, Event-Driven Workflows & Intelligent Escalation

-- 1. Extend aut_rules with execution tracking and rate limits
ALTER TABLE aut_rules ADD COLUMN IF NOT EXISTS last_successful_execution_at TIMESTAMP;
ALTER TABLE aut_rules ADD COLUMN IF NOT EXISTS last_failure_at TIMESTAMP;
ALTER TABLE aut_rules ADD COLUMN IF NOT EXISTS last_failure_summary TEXT;
ALTER TABLE aut_rules ADD COLUMN IF NOT EXISTS max_executions_per_hour INT NOT NULL DEFAULT 100;

-- 2. Extend aut_executions with retry, provenance, and deduplication tracking
ALTER TABLE aut_executions ADD COLUMN IF NOT EXISTS retry_count INT NOT NULL DEFAULT 0;
ALTER TABLE aut_executions ADD COLUMN IF NOT EXISTS max_retries INT NOT NULL DEFAULT 3;
ALTER TABLE aut_executions ADD COLUMN IF NOT EXISTS next_retry_at TIMESTAMP;
ALTER TABLE aut_executions ADD COLUMN IF NOT EXISTS provenance_chain TEXT;
ALTER TABLE aut_executions ADD COLUMN IF NOT EXISTS deduplicated BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_aut_exec_event_dedup ON aut_executions(rule_id, version_number, event_id, target_entity_reference);

-- 3. Persistent Event Deduplication & Idempotency Ledger (INV-AUT-03)
CREATE TABLE IF NOT EXISTS app_automation_event_dedup (
    id BIGSERIAL PRIMARY KEY,
    dedup_key VARCHAR(255) UNIQUE NOT NULL,
    rule_id VARCHAR(64) NOT NULL,
    version_number INT NOT NULL,
    event_id VARCHAR(128) NOT NULL,
    trigger_type VARCHAR(64) NOT NULL,
    target_entity_reference VARCHAR(128) NOT NULL,
    company_id VARCHAR(64) NOT NULL,
    execution_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_aut_dedup_rule_event ON app_automation_event_dedup(rule_id, event_id);
CREATE INDEX IF NOT EXISTS idx_aut_dedup_target ON app_automation_event_dedup(target_entity_reference);

-- 4. Intelligent SLA & Automation Escalation Records Ledger (INV-AUT-06)
CREATE TABLE IF NOT EXISTS app_automation_escalation_records (
    id BIGSERIAL PRIMARY KEY,
    escalation_record_id VARCHAR(64) UNIQUE NOT NULL,
    execution_id VARCHAR(64) NOT NULL,
    rule_id VARCHAR(64) NOT NULL,
    rule_version INT NOT NULL,
    ticket_reference VARCHAR(128) NOT NULL,
    company_id VARCHAR(64) NOT NULL,
    trigger_type VARCHAR(64) NOT NULL,
    trigger_event_id VARCHAR(128) NOT NULL,
    escalation_instance_id VARCHAR(64),
    target_team_or_queue VARCHAR(128),
    escalation_reason TEXT NOT NULL,
    sla_clock_state VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    status VARCHAR(32) NOT NULL DEFAULT 'ESCALATED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_aut_escalation_ticket_event UNIQUE (ticket_reference, trigger_type, trigger_event_id)
);

CREATE INDEX IF NOT EXISTS idx_aut_esc_rec_ticket ON app_automation_escalation_records(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_aut_esc_rec_company ON app_automation_escalation_records(company_id);

-- 5. Seed Module 139 SLA Breach & Workload-Aware Routing Rules
INSERT INTO aut_rules (
    rule_id, company_id, name, description, business_purpose, trigger_type, priority,
    conflict_policy, execution_mode, status, current_version, requires_approval,
    conditions_json, actions_json, created_by_id, created_by_name,
    published_by_id, published_by_name, published_at, max_executions_per_hour
) VALUES (
    'AUT-RULE-SLA-BREACH-ESCALATE', 'ALL',
    'Intelligent SLA Breach Specialist Escalation',
    'Escalates open high/urgent tickets when an SLA breach event fires and SLA clock is actively running.',
    'Ensure SLA breaches are escalated once with full rule-version provenance without notification storms.',
    'SLA_BREACHED', 5, 'STOP_AFTER_FIRST_MATCH', 'AUTOMATIC', 'PUBLISHED', 1, TRUE,
    '{"operator":"AND","children":[{"field":"ticket.status","conditionOperator":"NOT_IN","value":"RESOLVED,CLOSED"},{"field":"ticket.slaState","conditionOperator":"EQUALS","value":"BREACHED"}]}',
    '[{"actionType":"TRIGGER_ESCALATION","parameters":{"escalationReason":"Automated SLA breach escalation to L2 specialist team","targetQueueId":"QUEUE-TECH-L2"}},{"actionType":"REQUEST_NOTIFICATION","parameters":{"title":"SLA Breach Escalation","message":"Ticket breached SLA target and was escalated."}}]',
    1, 'System Administrator', 1, 'System Administrator', CURRENT_TIMESTAMP, 50
) ON CONFLICT (rule_id) DO NOTHING;

INSERT INTO aut_rule_versions (
    version_id, rule_id, version_number, trigger_type, conditions_json, actions_json,
    conflict_policy, published_by_id, published_by_name, published_at, changelog_summary
) VALUES (
    'VER-AUT-RULE-SLA-BREACH-ESCALATE-1', 'AUT-RULE-SLA-BREACH-ESCALATE', 1, 'SLA_BREACHED',
    '{"operator":"AND","children":[{"field":"ticket.status","conditionOperator":"NOT_IN","value":"RESOLVED,CLOSED"},{"field":"ticket.slaState","conditionOperator":"EQUALS","value":"BREACHED"}]}',
    '[{"actionType":"TRIGGER_ESCALATION","parameters":{"escalationReason":"Automated SLA breach escalation to L2 specialist team","targetQueueId":"QUEUE-TECH-L2"}},{"actionType":"REQUEST_NOTIFICATION","parameters":{"title":"SLA Breach Escalation","message":"Ticket breached SLA target and was escalated."}}]',
    'STOP_AFTER_FIRST_MATCH', 1, 'System Administrator', CURRENT_TIMESTAMP, 'Initial SLA breach intelligent escalation rule'
) ON CONFLICT (version_id) DO NOTHING;

INSERT INTO aut_rules (
    rule_id, company_id, name, description, business_purpose, trigger_type, priority,
    conflict_policy, execution_mode, status, current_version, requires_approval,
    conditions_json, actions_json, created_by_id, created_by_name,
    published_by_id, published_by_name, published_at, max_executions_per_hour
) VALUES (
    'AUT-RULE-WORKLOAD-AUTO-ASSIGN', 'ALL',
    'Workload-Aware Unassigned Ticket Router',
    'Routes unassigned tickets exceeding threshold to the highest-suitability eligible agent or fallback triage queue.',
    'Balance agent workload and prevent unassigned ticket starvation.',
    'TICKET_UNASSIGNED_DURATION_EXCEEDED', 15, 'STOP_AFTER_FIRST_MATCH', 'AUTOMATIC', 'PUBLISHED', 1, FALSE,
    '{"operator":"AND","children":[{"field":"ticket.status","conditionOperator":"EQUALS","value":"OPEN"},{"field":"ticket.assignedAgentId","conditionOperator":"IS_EMPTY"}]}',
    '[{"actionType":"ASSIGN_WORKLOAD_AWARE","parameters":{"fallbackQueueId":"QUEUE-TRIAGE","overrideExistingAssignee":false}}]',
    1, 'System Administrator', 1, 'System Administrator', CURRENT_TIMESTAMP, 100
) ON CONFLICT (rule_id) DO NOTHING;

INSERT INTO aut_rule_versions (
    version_id, rule_id, version_number, trigger_type, conditions_json, actions_json,
    conflict_policy, published_by_id, published_by_name, published_at, changelog_summary
) VALUES (
    'VER-AUT-RULE-WORKLOAD-AUTO-ASSIGN-1', 'AUT-RULE-WORKLOAD-AUTO-ASSIGN', 1, 'TICKET_UNASSIGNED_DURATION_EXCEEDED',
    '{"operator":"AND","children":[{"field":"ticket.status","conditionOperator":"EQUALS","value":"OPEN"},{"field":"ticket.assignedAgentId","conditionOperator":"IS_EMPTY"}]}',
    '[{"actionType":"ASSIGN_WORKLOAD_AWARE","parameters":{"fallbackQueueId":"QUEUE-TRIAGE","overrideExistingAssignee":false}}]',
    'STOP_AFTER_FIRST_MATCH', 1, 'System Administrator', CURRENT_TIMESTAMP, 'Initial workload-aware unassigned ticket routing rule'
) ON CONFLICT (version_id) DO NOTHING;
