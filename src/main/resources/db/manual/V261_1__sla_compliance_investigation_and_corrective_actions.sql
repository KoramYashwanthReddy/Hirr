-- =========================================================================
-- MODULE 50: SLA COMPLIANCE ANALYTICS, BREACH INVESTIGATION & CORRECTIVE ACTIONS
-- Migration: V261_1__sla_compliance_investigation_and_corrective_actions.sql
-- =========================================================================

-- 1. Support Breach Investigations
CREATE TABLE IF NOT EXISTS support_breach_investigations (
    id VARCHAR(64) PRIMARY KEY,
    breach_id VARCHAR(64) NOT NULL,
    ticket_reference VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    status VARCHAR(32) NOT NULL,
    assigned_investigator_id BIGINT,
    assigned_investigator_name VARCHAR(255),
    summary VARCHAR(500),
    cause_classification VARCHAR(64),
    findings TEXT,
    evidence_references TEXT,
    reviewer_id BIGINT,
    reviewer_name VARCHAR(255),
    review_decision VARCHAR(32),
    review_notes TEXT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    opened_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_inv_breach_id ON support_breach_investigations (breach_id);
CREATE INDEX IF NOT EXISTS idx_inv_ticket_ref ON support_breach_investigations (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_inv_company_id ON support_breach_investigations (company_id);
CREATE INDEX IF NOT EXISTS idx_inv_status ON support_breach_investigations (status);
CREATE INDEX IF NOT EXISTS idx_inv_investigator ON support_breach_investigations (assigned_investigator_id);

-- 2. Support Breach Investigation History (Append-Only Audit Trail)
CREATE TABLE IF NOT EXISTS support_breach_investigation_history (
    id VARCHAR(64) PRIMARY KEY,
    investigation_id VARCHAR(64) NOT NULL REFERENCES support_breach_investigations (id) ON DELETE CASCADE,
    action_type VARCHAR(64) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32),
    actor_id BIGINT,
    actor_name VARCHAR(255),
    actor_role VARCHAR(64),
    notes TEXT,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_inv_hist_inv_id ON support_breach_investigation_history (investigation_id);
CREATE INDEX IF NOT EXISTS idx_inv_hist_recorded_at ON support_breach_investigation_history (recorded_at);

-- 3. Support Corrective Actions
CREATE TABLE IF NOT EXISTS support_corrective_actions (
    id VARCHAR(64) PRIMARY KEY,
    investigation_id VARCHAR(64) NOT NULL REFERENCES support_breach_investigations (id) ON DELETE CASCADE,
    company_id VARCHAR(64),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    priority VARCHAR(32) NOT NULL,
    owner_user_id BIGINT NOT NULL,
    owner_name VARCHAR(255) NOT NULL,
    supporting_team_id VARCHAR(64),
    supporting_team_name VARCHAR(255),
    due_date TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL,
    progress_notes TEXT,
    blockers TEXT,
    completion_notes TEXT,
    completion_evidence_references TEXT,
    completed_at TIMESTAMP WITH TIME ZONE,
    verifier_user_id BIGINT,
    verifier_name VARCHAR(255),
    verification_decision VARCHAR(32),
    verification_notes TEXT,
    verified_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_act_investigation_id ON support_corrective_actions (investigation_id);
CREATE INDEX IF NOT EXISTS idx_act_company_id ON support_corrective_actions (company_id);
CREATE INDEX IF NOT EXISTS idx_act_status ON support_corrective_actions (status);
CREATE INDEX IF NOT EXISTS idx_act_owner ON support_corrective_actions (owner_user_id);
CREATE INDEX IF NOT EXISTS idx_act_due_date ON support_corrective_actions (due_date);

-- 4. Support Corrective Action History (Append-Only Audit Trail)
CREATE TABLE IF NOT EXISTS support_corrective_action_history (
    id VARCHAR(64) PRIMARY KEY,
    action_id VARCHAR(64) NOT NULL REFERENCES support_corrective_actions (id) ON DELETE CASCADE,
    action_type VARCHAR(64) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32),
    actor_id BIGINT,
    actor_name VARCHAR(255),
    notes TEXT,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_act_hist_action_id ON support_corrective_action_history (action_id);
CREATE INDEX IF NOT EXISTS idx_act_hist_recorded_at ON support_corrective_action_history (recorded_at);

-- 5. Seed Demonstration Investigation and Corrective Action for Historical Verification
INSERT INTO support_breach_investigations (
    id, breach_id, ticket_reference, company_id, status, assigned_investigator_id,
    assigned_investigator_name, summary, cause_classification, findings, evidence_references,
    opened_at, created_at, updated_at, version
) VALUES (
    'INV-DEMO-001', 'BREACH-DEMO-001', 'HIRR-TEST-9901', 'GLOBAL', 'IN_PROGRESS', 101,
    'Lead Support Investigator', 'Investigation of Tier 2 Technical Queue Breach',
    'ROUTING_ASSIGNMENT_DELAY', 'Initial triage failed to identify Sev-1 ticket urgency; routing re-attempt timed out after 30 minutes.',
    '["att-audit-001", "log-escalation-001"]',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_breach_investigation_history (
    id, investigation_id, action_type, from_status, to_status, actor_id, actor_name, actor_role, notes, recorded_at
) VALUES (
    'INV-HIST-001', 'INV-DEMO-001', 'OPENED', NULL, 'OPEN', 101, 'Lead Support Investigator', 'ROLE_SUPPORT_MANAGER', 'Investigation initiated following confirmed SLA breach', CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_corrective_actions (
    id, investigation_id, company_id, title, description, category, priority, owner_user_id,
    owner_name, supporting_team_id, supporting_team_name, due_date, status, progress_notes,
    created_at, updated_at, version
) VALUES (
    'ACT-DEMO-001', 'INV-DEMO-001', 'GLOBAL', 'Configure Auto-Escalation Alert for Tier-2 Unassigned Tickets',
    'Set up automated paging alert for high severity tickets sitting unassigned in queue past 15 minutes.',
    'TOOLING_AUTOMATION', 'HIGH', 101, 'Lead Support Investigator', 'TEAM-TIER-2-TECH',
    'Tier 2 Technical Support', CURRENT_TIMESTAMP + INTERVAL '7 days', 'IN_PROGRESS',
    'Alert webhook tested in staging environment.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
) ON CONFLICT (id) DO NOTHING;

INSERT INTO support_corrective_action_history (
    id, action_id, action_type, from_status, to_status, actor_id, actor_name, notes, recorded_at
) VALUES (
    'ACT-HIST-001', 'ACT-DEMO-001', 'CREATED', NULL, 'OPEN', 101, 'Lead Support Investigator', 'Action created from breach investigation findings', CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

