-- =========================================================================
-- HIRRAPP ENTERPRISE SUPPORT SYSTEM
-- V260_1: Escalation Service, Multi-Level Routing & Ownership Transfer (Module 49)
-- Phase 10 — SLA & Escalation Services
-- =========================================================================

-- 1. Escalation Policies
CREATE TABLE IF NOT EXISTS support_escalation_policies (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL', -- GLOBAL, TENANT
    company_id VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', -- DRAFT, ACTIVE, INACTIVE, ARCHIVED
    version INT NOT NULL DEFAULT 1,
    matching_priorities VARCHAR(255), -- Comma-separated: CRITICAL,HIGH,MEDIUM,LOW
    matching_severities VARCHAR(255), -- Comma-separated: SEV1,SEV2,SEV3,SEV4
    matching_categories VARCHAR(255), -- Comma-separated category codes
    matching_trigger_types VARCHAR(255), -- Comma-separated trigger types
    created_by VARCHAR(128) NOT NULL,
    updated_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_esc_pol_scope_status ON support_escalation_policies(scope, status);
CREATE INDEX IF NOT EXISTS idx_esc_pol_company ON support_escalation_policies(company_id);

-- 2. Ordered Escalation Levels
CREATE TABLE IF NOT EXISTS support_escalation_levels (
    id VARCHAR(64) PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL REFERENCES support_escalation_policies(id) ON DELETE CASCADE,
    level_number INT NOT NULL,
    name VARCHAR(255) NOT NULL,
    target_type VARCHAR(64) NOT NULL, -- QUEUE, TEAM, SPECIALIST_GROUP, SUPPORT_MANAGER, ESCALATION_MANAGER, SPECIFIC_USER
    target_id VARCHAR(128) NOT NULL,
    target_name VARCHAR(255) NOT NULL,
    transfer_ownership BOOLEAN NOT NULL DEFAULT TRUE,
    requires_acknowledgement BOOLEAN NOT NULL DEFAULT FALSE,
    acknowledgement_timeout_minutes INT NOT NULL DEFAULT 0,
    fallback_target_type VARCHAR(64),
    fallback_target_id VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_esc_level_order UNIQUE (policy_id, level_number)
);

CREATE INDEX IF NOT EXISTS idx_esc_lvl_policy ON support_escalation_levels(policy_id, level_number);

-- 3. Escalation Workflow Instances
CREATE TABLE IF NOT EXISTS support_escalation_instances (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    policy_id VARCHAR(64) NOT NULL REFERENCES support_escalation_policies(id),
    policy_version INT NOT NULL,
    current_level_number INT NOT NULL,
    max_level_number INT NOT NULL,
    status VARCHAR(32) NOT NULL, -- PENDING, PROCESSING, ASSIGNED, AWAITING_ACKNOWLEDGEMENT, ACKNOWLEDGED, ESCALATED, COMPLETED, FAILED, CANCELLED
    trigger_type VARCHAR(64) NOT NULL, -- SLA_FIRST_RESPONSE_BREACH, SLA_RESOLUTION_BREACH, CRITICAL_SEVERITY, HIGH_IMPACT, MANUAL_ESCALATION, AGENT_UNAVAILABLE
    trigger_reason TEXT NOT NULL,
    trigger_event_id VARCHAR(128),
    previous_assignee_id VARCHAR(64),
    previous_assignee_name VARCHAR(128),
    previous_queue_id VARCHAR(64),
    current_assignee_id VARCHAR(64),
    current_assignee_name VARCHAR(128),
    current_queue_id VARCHAR(64),
    current_target_type VARCHAR(64) NOT NULL,
    current_target_id VARCHAR(128) NOT NULL,
    fallback_used BOOLEAN NOT NULL DEFAULT FALSE,
    fallback_reason TEXT,
    acknowledged_by VARCHAR(128),
    acknowledged_at TIMESTAMP WITH TIME ZONE,
    acknowledgement_deadline TIMESTAMP WITH TIME ZONE,
    initiated_by VARCHAR(128) NOT NULL,
    retry_count INT NOT NULL DEFAULT 0,
    last_error_message TEXT,
    completed_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 1,
    CONSTRAINT uq_esc_trigger_event UNIQUE (ticket_reference, trigger_type, trigger_event_id)
);

CREATE INDEX IF NOT EXISTS idx_esc_inst_ticket ON support_escalation_instances(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_esc_inst_status ON support_escalation_instances(status);
CREATE INDEX IF NOT EXISTS idx_esc_inst_policy ON support_escalation_instances(policy_id);

-- 4. Durable Escalation Transition History
CREATE TABLE IF NOT EXISTS support_escalation_history (
    id VARCHAR(64) PRIMARY KEY,
    escalation_id VARCHAR(64) NOT NULL REFERENCES support_escalation_instances(id) ON DELETE CASCADE,
    ticket_reference VARCHAR(64) NOT NULL,
    level_number INT NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    action_type VARCHAR(64) NOT NULL, -- TRIGGERED, TARGET_SELECTED, OWNERSHIP_TRANSFERRED, ACKNOWLEDGED, ADVANCED, FALLBACK_INVOKED, RETRIED, CANCELLED, COMPLETED, FAILED
    actor_id VARCHAR(128) NOT NULL,
    actor_role VARCHAR(64) NOT NULL,
    reason TEXT,
    details TEXT, -- JSON string or description
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_esc_hist_instance ON support_escalation_history(escalation_id, recorded_at);
CREATE INDEX IF NOT EXISTS idx_esc_hist_ticket ON support_escalation_history(ticket_reference);

-- Seed Initial Policies
INSERT INTO support_escalation_policies (id, name, description, scope, company_id, status, version, matching_priorities, matching_severities, matching_trigger_types, created_by, updated_by)
VALUES 
('ESC-POL-CRIT-SLA', 'Critical SLA Breach Multi-Level Escalation', 'Multi-level routing for critical tickets with confirmed SLA breaches', 'GLOBAL', NULL, 'ACTIVE', 1, 'CRITICAL,HIGH', 'SEV1,SEV2', 'SLA_FIRST_RESPONSE_BREACH,SLA_RESOLUTION_BREACH,CRITICAL_SEVERITY', 'SYSTEM', 'SYSTEM'),
('ESC-POL-GLOBAL-DEFAULT', 'Global Default Support Escalation', 'Standard two-tier escalation workflow for overdue or unresolved tickets', 'GLOBAL', NULL, 'ACTIVE', 1, 'MEDIUM,LOW', NULL, 'SLA_RESOLUTION_BREACH,MANUAL_ESCALATION', 'SYSTEM', 'SYSTEM')
ON CONFLICT (id) DO NOTHING;

INSERT INTO support_escalation_levels (id, policy_id, level_number, name, target_type, target_id, target_name, transfer_ownership, requires_acknowledgement, acknowledgement_timeout_minutes, fallback_target_type, fallback_target_id)
VALUES
('ESCL-CRIT-1', 'ESC-POL-CRIT-SLA', 1, 'Tier 2 Specialist Support', 'TEAM', 'TEAM-TIER-2-TECH', 'Tier 2 Technical Support Specialists', TRUE, TRUE, 30, 'QUEUE', 'Q-ESCALATION-HOLD'),
('ESCL-CRIT-2', 'ESC-POL-CRIT-SLA', 2, 'Support Operations Manager', 'SUPPORT_MANAGER', 'ROLE_SUPPORT_MANAGER', 'Duty Support Manager', TRUE, TRUE, 60, 'ESCALATION_MANAGER', 'ROLE_ESCALATION_MANAGER'),
('ESCL-CRIT-3', 'ESC-POL-CRIT-SLA', 3, 'Executive Escalation Incident Commander', 'ESCALATION_MANAGER', 'ROLE_ESCALATION_MANAGER', 'Enterprise Escalation Manager', TRUE, FALSE, 0, NULL, NULL),
('ESCL-DEF-1', 'ESC-POL-GLOBAL-DEFAULT', 1, 'Senior Support Queue', 'QUEUE', 'Q-SENIOR-SUPPORT', 'Senior Support Queue', TRUE, FALSE, 0, 'SUPPORT_MANAGER', 'ROLE_SUPPORT_MANAGER'),
('ESCL-DEF-2', 'ESC-POL-GLOBAL-DEFAULT', 2, 'Support Manager Review', 'SUPPORT_MANAGER', 'ROLE_SUPPORT_MANAGER', 'Duty Support Manager', TRUE, TRUE, 120, NULL, NULL)
ON CONFLICT (id) DO NOTHING;

