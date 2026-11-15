-- ============================================================================
-- HIRRAPP MODULE 90: QUALITY IMPROVEMENT PLANS, AGENT COACHING & SUPPORT PROCESS OPTIMIZATION
-- Migration: V295_4
-- Description: DDL and seed data for Quality Improvement Plans, Measurable Objectives,
--              Action Items, Coaching Sessions, Follow-Up Assessments, and Process Optimization.
-- ============================================================================

-- 1. Quality Improvement Plans
CREATE TABLE IF NOT EXISTS qip_plans (
    id BIGSERIAL PRIMARY KEY,
    plan_id VARCHAR(64) UNIQUE NOT NULL,
    company_id VARCHAR(64),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    plan_type VARCHAR(64) NOT NULL, -- INDIVIDUAL_AGENT_IMPROVEMENT, TEAM_PERFORMANCE_IMPROVEMENT, SUPPORT_PROCESS_IMPROVEMENT, etc.
    business_justification TEXT,
    target_type VARCHAR(32) NOT NULL, -- AGENT, TEAM, PROCESS
    target_agent_id BIGINT,
    target_team_id VARCHAR(64),
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', -- DRAFT, PENDING_APPROVAL, APPROVED, ACTIVE, ON_HOLD, UNDER_REVIEW, COMPLETED, CANCELLED
    plan_owner_id BIGINT NOT NULL,
    responsible_manager_id BIGINT,
    planned_start_date DATE,
    target_completion_date DATE,
    actual_completion_date DATE,
    completion_summary TEXT,
    overall_outcome VARCHAR(32), -- ACHIEVED, PARTIALLY_ACHIEVED, NOT_ACHIEVED, INSUFFICIENT_DATA
    version INT NOT NULL DEFAULT 1,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_plans_company ON qip_plans(company_id);
CREATE INDEX IF NOT EXISTS idx_qip_plans_status ON qip_plans(status);
CREATE INDEX IF NOT EXISTS idx_qip_plans_owner ON qip_plans(plan_owner_id);
CREATE INDEX IF NOT EXISTS idx_qip_plans_target_agent ON qip_plans(target_agent_id);

-- 2. Measurable Improvement Objectives
CREATE TABLE IF NOT EXISTS qip_objectives (
    id BIGSERIAL PRIMARY KEY,
    objective_id VARCHAR(64) UNIQUE NOT NULL,
    plan_id VARCHAR(64) NOT NULL REFERENCES qip_plans(plan_id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    dimension VARCHAR(64),
    measurement_source VARCHAR(64) NOT NULL,
    measurement_unit VARCHAR(32) NOT NULL DEFAULT '%',
    measurement_direction VARCHAR(32) NOT NULL DEFAULT 'INCREASE', -- INCREASE, DECREASE, MAINTAIN_RANGE, PROCESS_COMPLETION
    baseline_value NUMERIC(10, 2),
    target_value NUMERIC(10, 2),
    current_value NUMERIC(10, 2),
    start_date DATE,
    due_date DATE,
    status VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED', -- NOT_STARTED, IN_PROGRESS, ACHIEVED, NOT_ACHIEVED
    verification_method VARCHAR(128),
    outcome VARCHAR(32),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_objectives_plan ON qip_objectives(plan_id);

-- 3. Action Items
CREATE TABLE IF NOT EXISTS qip_actions (
    id BIGSERIAL PRIMARY KEY,
    action_id VARCHAR(64) UNIQUE NOT NULL,
    plan_id VARCHAR(64) NOT NULL REFERENCES qip_plans(plan_id) ON DELETE CASCADE,
    objective_id VARCHAR(64),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    assigned_owner_id BIGINT NOT NULL,
    due_date DATE,
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED
    block_reason TEXT,
    completion_notes TEXT,
    completion_evidence TEXT,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_actions_plan ON qip_actions(plan_id);
CREATE INDEX IF NOT EXISTS idx_qip_actions_assigned ON qip_actions(assigned_owner_id);
CREATE INDEX IF NOT EXISTS idx_qip_actions_status ON qip_actions(status);

-- 4. Coaching Sessions
CREATE TABLE IF NOT EXISTS qip_coaching_sessions (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(64) UNIQUE NOT NULL,
    plan_id VARCHAR(64) REFERENCES qip_plans(plan_id) ON DELETE SET NULL,
    coach_id BIGINT NOT NULL,
    agent_id BIGINT NOT NULL,
    session_title VARCHAR(255) NOT NULL,
    session_type VARCHAR(64) NOT NULL, -- QUALITY_REVIEW_COACHING, TROUBLESHOOTING_COACHING, COMMUNICATION_COACHING, etc.
    scheduled_start_time TIMESTAMP NOT NULL,
    scheduled_end_time TIMESTAMP NOT NULL,
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED', -- PLANNED, SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED, RESCHEDULED
    agenda TEXT,
    private_notes TEXT,
    agent_visible_notes TEXT,
    agreed_actions TEXT,
    follow_up_date DATE,
    cancellation_reason TEXT,
    reschedule_reason TEXT,
    outcome_summary TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_coaching_plan ON qip_coaching_sessions(plan_id);
CREATE INDEX IF NOT EXISTS idx_qip_coaching_coach ON qip_coaching_sessions(coach_id);
CREATE INDEX IF NOT EXISTS idx_qip_coaching_agent ON qip_coaching_sessions(agent_id);
CREATE INDEX IF NOT EXISTS idx_qip_coaching_status ON qip_coaching_sessions(status);

-- 5. Evidence References
CREATE TABLE IF NOT EXISTS qip_evidence_references (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(64) UNIQUE NOT NULL,
    plan_id VARCHAR(64) NOT NULL REFERENCES qip_plans(plan_id) ON DELETE CASCADE,
    objective_id VARCHAR(64),
    source_module VARCHAR(32) NOT NULL, -- MODULE_88_QUALITY, MODULE_89_CX, SUPPORT_TICKETS
    source_entity_type VARCHAR(64) NOT NULL, -- QUALITY_REVIEW, AGENT_SCORECARD, FEEDBACK_RESPONSE, REPEAT_CONTACT
    source_entity_id VARCHAR(128) NOT NULL,
    evidence_summary TEXT,
    metric_name VARCHAR(64),
    metric_value NUMERIC(10, 2),
    measurement_date TIMESTAMP,
    access_restriction VARCHAR(32) NOT NULL DEFAULT 'CONFIDENTIAL',
    recorded_by_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_evidence_plan ON qip_evidence_references(plan_id);

-- 6. Follow-Up Assessments
CREATE TABLE IF NOT EXISTS qip_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(64) UNIQUE NOT NULL,
    plan_id VARCHAR(64) NOT NULL REFERENCES qip_plans(plan_id) ON DELETE CASCADE,
    assessment_period VARCHAR(64) NOT NULL,
    baseline_summary TEXT,
    observed_result_summary TEXT,
    overall_outcome VARCHAR(32) NOT NULL, -- ACHIEVED, PARTIALLY_ACHIEVED, NOT_ACHIEVED, INSUFFICIENT_DATA, NOT_APPLICABLE
    explanation TEXT NOT NULL,
    limitations TEXT,
    follow_up_recommendation TEXT,
    assessor_id BIGINT NOT NULL,
    assessed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_by_id BIGINT,
    verified_at TIMESTAMP,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED', -- UNVERIFIED, VERIFIED, REJECTED
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_assessments_plan ON qip_assessments(plan_id);

-- 7. Process Improvement Initiatives
CREATE TABLE IF NOT EXISTS qip_process_initiatives (
    id BIGSERIAL PRIMARY KEY,
    initiative_id VARCHAR(64) UNIQUE NOT NULL,
    title VARCHAR(255) NOT NULL,
    problem_statement TEXT NOT NULL,
    business_justification TEXT NOT NULL,
    affected_process VARCHAR(128) NOT NULL,
    company_id VARCHAR(64),
    affected_queue_or_team VARCHAR(128),
    proposed_change TEXT NOT NULL,
    expected_benefits TEXT NOT NULL,
    risk_assessment TEXT NOT NULL,
    dependencies TEXT,
    success_criteria TEXT NOT NULL,
    pilot_scope TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', -- DRAFT, SUBMITTED, UNDER_REVIEW, APPROVED, REJECTED, PLANNED, IN_PROGRESS, VALIDATING, COMPLETED, ROLLED_BACK, CANCELLED
    proposer_id BIGINT NOT NULL,
    approver_id BIGINT,
    planned_start_date DATE,
    target_completion_date DATE,
    actual_completion_date DATE,
    outcome_summary TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_proc_status ON qip_process_initiatives(status);
CREATE INDEX IF NOT EXISTS idx_qip_proc_company ON qip_process_initiatives(company_id);

-- 8. Process Approvals
CREATE TABLE IF NOT EXISTS qip_process_approvals (
    id BIGSERIAL PRIMARY KEY,
    approval_id VARCHAR(64) UNIQUE NOT NULL,
    initiative_id VARCHAR(64) NOT NULL REFERENCES qip_process_initiatives(initiative_id) ON DELETE CASCADE,
    decision VARCHAR(32) NOT NULL, -- APPROVED, REJECTED, CONDITIONS_REQUIRED
    approver_id BIGINT NOT NULL,
    approver_name VARCHAR(128),
    decision_reason TEXT NOT NULL,
    conditions TEXT,
    decided_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_proc_approvals_init ON qip_process_approvals(initiative_id);

-- 9. Process Rollbacks
CREATE TABLE IF NOT EXISTS qip_process_rollbacks (
    id BIGSERIAL PRIMARY KEY,
    rollback_id VARCHAR(64) UNIQUE NOT NULL,
    initiative_id VARCHAR(64) NOT NULL REFERENCES qip_process_initiatives(initiative_id) ON DELETE CASCADE,
    rollback_reason TEXT NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(128),
    rollback_timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    outcome_notes TEXT
);

CREATE INDEX IF NOT EXISTS idx_qip_proc_rollbacks_init ON qip_process_rollbacks(initiative_id);

-- 10. Audit Events Ledger
CREATE TABLE IF NOT EXISTS qip_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(128) NOT NULL,
    summary TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_qip_audit_entity ON qip_audit_events(entity_type, entity_id);

-- Baseline Seed Data
INSERT INTO qip_plans (
    plan_id, company_id, title, description, plan_type, business_justification,
    target_type, priority, status, plan_owner_id, responsible_manager_id,
    planned_start_date, target_completion_date, version, created_by_id
) VALUES (
    'QIP-TEMPLATE-001', 'ALL', 'Support Troubleshooting Thoroughness & First Contact Accuracy',
    'Standard quality improvement initiative to ensure comprehensive diagnostic logs and clear customer explanations.',
    'SUPPORT_PROCESS_IMPROVEMENT', 'Identified recurring diagnostic gaps in Tier 2 escalation reviews.',
    'PROCESS', 'HIGH', 'ACTIVE', 1, 1, CURRENT_DATE, CURRENT_DATE + INTERVAL '30 days', 1, 1
) ON CONFLICT (plan_id) DO NOTHING;

INSERT INTO qip_process_initiatives (
    initiative_id, title, problem_statement, business_justification, affected_process,
    affected_queue_or_team, proposed_change, expected_benefits, risk_assessment,
    success_criteria, status, proposer_id
) VALUES (
    'QPI-TEMPLATE-001', 'Standardized API Escalation Triage Protocol',
    'Escalations to core engineering lack standardized cURL reproductions and payload traces.',
    'Reduces Tier 3 engineering bounce rate and accelerates bug turnaround time.',
    'Tier 2 to Tier 3 Escalation Protocol', 'Technical Integration Support',
    'Implement mandatory reproduction template and cURL generator in ticket triage.',
    'Expected 30% reduction in escalation turnaround and zero diagnostic bounces.',
    'Low risk: training required for support specialists during weekly sync.',
    'Zero unverified escalations accepted by engineering within 30-day pilot.',
    'APPROVED', 1
) ON CONFLICT (initiative_id) DO NOTHING;

