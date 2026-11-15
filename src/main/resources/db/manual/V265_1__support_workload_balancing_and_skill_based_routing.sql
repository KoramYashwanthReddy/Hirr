-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V265.1
-- DOMAIN: SUPPORT_WORKLOAD_BALANCING_AND_SKILL_BASED_ROUTING
-- MODULE: 54 - Workload Balancing, Skill-Based Routing & Capacity Planning
-- PHASE: 11 - Support Administration & Team Governance
-- AUTHOR: HirrApp Enterprise Architecture & Support Operations Team
-- ==============================================================================

-- 1. SUPPORT ROUTING POLICIES TABLE
CREATE TABLE IF NOT EXISTS support_routing_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    department_id VARCHAR(64),
    queue_id VARCHAR(64),
    required_skills VARCHAR(512),
    minimum_proficiency VARCHAR(32) NOT NULL DEFAULT 'INTERMEDIATE',
    max_utilization_threshold INT NOT NULL DEFAULT 85,
    match_urgency_priority BOOLEAN NOT NULL DEFAULT true,
    active BOOLEAN NOT NULL DEFAULT true,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_srp_name_scope UNIQUE (name, scope_type, scope_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_srp_policy_id ON support_routing_policies (policy_id);
CREATE INDEX IF NOT EXISTS idx_srp_dept_queue ON support_routing_policies (department_id, queue_id);
CREATE INDEX IF NOT EXISTS idx_srp_active ON support_routing_policies (active);
CREATE INDEX IF NOT EXISTS idx_srp_scope ON support_routing_policies (scope_type, scope_id);

-- 2. SUPPORT ROUTING DECISION RECORDS TABLE
CREATE TABLE IF NOT EXISTS support_routing_decisions (
    id BIGSERIAL PRIMARY KEY,
    decision_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(64) NOT NULL,
    policy_id VARCHAR(64),
    policy_name VARCHAR(128),
    selected_agent_id BIGINT,
    selected_agent_email VARCHAR(128),
    previous_agent_id BIGINT,
    assigned_queue_id VARCHAR(64),
    assigned_department_id VARCHAR(64),
    outcome VARCHAR(32) NOT NULL,
    reason TEXT,
    candidate_count INT NOT NULL DEFAULT 0,
    top_candidate_score NUMERIC(6, 2),
    score_summary TEXT,
    actor VARCHAR(128) NOT NULL DEFAULT 'ROUTING_ENGINE',
    correlation_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_srd_decision_id ON support_routing_decisions (decision_id);
CREATE INDEX IF NOT EXISTS idx_srd_ticket_ref ON support_routing_decisions (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_srd_outcome ON support_routing_decisions (outcome);
CREATE INDEX IF NOT EXISTS idx_srd_agent ON support_routing_decisions (selected_agent_id);
CREATE INDEX IF NOT EXISTS idx_srd_created_at ON support_routing_decisions (created_at DESC);

-- 3. SEED CANONICAL ROUTING POLICIES
INSERT INTO support_routing_policies (
    policy_id, name, description, department_id, queue_id, required_skills, minimum_proficiency, max_utilization_threshold, match_urgency_priority, active, scope_type, created_by
)
VALUES
    ('POL-TECH-ESCALATIONS', 'Technical Escalations Specialist Routing', 'Routes complex defects, API issues, and infrastructure incidents to verified technical specialists.', 'DEPT-TECHNICAL-OPERATIONS', 'QUEUE-TECHNICAL-ESCALATIONS', 'SKILL-API-INTEGRATIONS,SKILL-AUTH-SECURITY', 'INTERMEDIATE', 85, true, true, 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('POL-BILLING-OPERATIONS', 'Billing, Invoice & Tax Routing', 'Directs payment failures, tax questions, and subscription adjustments to certified billing specialists.', 'DEPT-BILLING-OPERATIONS', 'QUEUE-BILLING-FINANCE', 'SKILL-BILLING-PAYMENTS', 'INTERMEDIATE', 90, true, true, 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('POL-TRUST-SAFETY', 'Trust, Identity & Security Review Routing', 'Directs candidate identity disputes, safety reports, and account takeovers to verified security specialists.', 'DEPT-TRUST-SAFETY', 'QUEUE-ACCOUNT-VERIFICATION', 'SKILL-AUTH-SECURITY', 'ADVANCED', 80, true, true, 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('POL-CUSTOMER-SUPPORT', 'General Tier 1 Intake & Triage Routing', 'Distributes general inquiries, candidate portal questions, and FAQ triage fairly across tier 1 agents.', 'DEPT-CUSTOMER-SUPPORT', 'QUEUE-GENERAL-INTAKE', '', 'BEGINNER', 95, false, true, 'GLOBAL', 'SYSTEM_BOOTSTRAP'),
    ('POL-CUSTOMER-SUCCESS', 'Dedicated Enterprise Account Routing', 'Allocates high-tier enterprise candidate and recruiter tickets to dedicated customer success managers.', 'DEPT-CUSTOMER-SUCCESS', 'QUEUE-ENTERPRISE-ACME', 'SKILL-API-INTEGRATIONS', 'ADVANCED', 85, true, true, 'GLOBAL', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (policy_id) DO NOTHING;

