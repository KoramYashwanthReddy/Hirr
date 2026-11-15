-- ============================================================================
-- V295_1__company_onboarding_adoption_monitoring_and_proactive_support.sql
-- HirrApp — Module 87: Company Onboarding, Adoption Monitoring & Proactive Support
-- Phase 18: Customer Success & Quality Assurance
-- ============================================================================

-- 1. Onboarding Templates Table
CREATE TABLE IF NOT EXISTS cs_onboarding_templates (
    id BIGSERIAL PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    applicable_segment VARCHAR(32) NOT NULL DEFAULT 'ALL', -- ALL, ENTERPRISE, MID_MARKET, SMB, STARTUP
    applicable_category VARCHAR(64) DEFAULT 'GENERAL',
    status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED', -- DRAFT, PUBLISHED, RETIRED
    version INTEGER NOT NULL DEFAULT 1,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csot_template_id ON cs_onboarding_templates (template_id);
CREATE INDEX IF NOT EXISTS idx_csot_segment ON cs_onboarding_templates (applicable_segment);
CREATE INDEX IF NOT EXISTS idx_csot_status ON cs_onboarding_templates (status);

-- 2. Onboarding Template Milestones Table
CREATE TABLE IF NOT EXISTS cs_onboarding_template_milestones (
    id BIGSERIAL PRIMARY KEY,
    milestone_def_id VARCHAR(64) NOT NULL UNIQUE,
    template_id VARCHAR(64) NOT NULL REFERENCES cs_onboarding_templates(template_id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    display_order INTEGER NOT NULL DEFAULT 0,
    required_flag BOOLEAN NOT NULL DEFAULT TRUE,
    default_owner_role VARCHAR(64) DEFAULT 'CUSTOMER_SUCCESS_MANAGER',
    offset_days INTEGER NOT NULL DEFAULT 7,
    category VARCHAR(64) DEFAULT 'SETUP', -- SETUP, VERIFICATION, TEAM, WORKFLOW, ADOPTION, REVIEW
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csotm_tpl_id ON cs_onboarding_template_milestones (template_id);
CREATE INDEX IF NOT EXISTS idx_csotm_order ON cs_onboarding_template_milestones (display_order);

-- 3. Company Onboardings Table
CREATE TABLE IF NOT EXISTS cs_company_onboardings (
    id BIGSERIAL PRIMARY KEY,
    onboarding_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    relationship_id VARCHAR(64),
    template_id VARCHAR(64) NOT NULL,
    template_version INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED', -- NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED
    assigned_owner_id BIGINT,
    assigned_owner_name VARCHAR(128),
    start_date TIMESTAMP WITHOUT TIME ZONE DEFAULT NOW(),
    target_completion_date TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    progress_percentage INTEGER NOT NULL DEFAULT 0,
    blocker_summary TEXT,
    cancellation_reason TEXT,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csco_onb_id ON cs_company_onboardings (onboarding_id);
CREATE INDEX IF NOT EXISTS idx_csco_company_id ON cs_company_onboardings (company_id);
CREATE INDEX IF NOT EXISTS idx_csco_rel_id ON cs_company_onboardings (relationship_id);
CREATE INDEX IF NOT EXISTS idx_csco_status ON cs_company_onboardings (status);
CREATE INDEX IF NOT EXISTS idx_csco_owner ON cs_company_onboardings (assigned_owner_id);

-- 4. Company Onboarding Milestones Table
CREATE TABLE IF NOT EXISTS cs_company_onboarding_milestones (
    id BIGSERIAL PRIMARY KEY,
    milestone_id VARCHAR(64) NOT NULL UNIQUE,
    onboarding_id VARCHAR(64) NOT NULL REFERENCES cs_company_onboardings(onboarding_id) ON DELETE CASCADE,
    template_milestone_id VARCHAR(64),
    title VARCHAR(255) NOT NULL,
    description TEXT,
    display_order INTEGER NOT NULL DEFAULT 0,
    required_flag BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED', -- NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, SKIPPED
    assigned_owner_id BIGINT,
    assigned_owner_name VARCHAR(128),
    target_date TIMESTAMP WITHOUT TIME ZONE,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    completion_notes TEXT,
    blocker_details TEXT,
    exception_reason TEXT,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cscom_milestone_id ON cs_company_onboarding_milestones (milestone_id);
CREATE INDEX IF NOT EXISTS idx_cscom_onb_id ON cs_company_onboarding_milestones (onboarding_id);
CREATE INDEX IF NOT EXISTS idx_cscom_status ON cs_company_onboarding_milestones (status);
CREATE INDEX IF NOT EXISTS idx_cscom_target ON cs_company_onboarding_milestones (target_date);

-- 5. Onboarding Blockers Table
CREATE TABLE IF NOT EXISTS cs_onboarding_blockers (
    id BIGSERIAL PRIMARY KEY,
    blocker_id VARCHAR(64) NOT NULL UNIQUE,
    onboarding_id VARCHAR(64) NOT NULL REFERENCES cs_company_onboardings(onboarding_id) ON DELETE CASCADE,
    milestone_id VARCHAR(64) REFERENCES cs_company_onboarding_milestones(milestone_id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    category VARCHAR(64) NOT NULL, -- TECHNICAL, VERIFICATION_PENDING, CUSTOMER_UNRESPONSIVE, PRODUCT_LIMITATION, CONTRACTUAL
    description TEXT NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'HIGH', -- LOW, MEDIUM, HIGH, CRITICAL
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, IN_PROGRESS, RESOLVED, CANCELLED
    assigned_owner_id BIGINT,
    assigned_owner_name VARCHAR(128),
    resolution_summary TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csob_blocker_id ON cs_onboarding_blockers (blocker_id);
CREATE INDEX IF NOT EXISTS idx_csob_onb_id ON cs_onboarding_blockers (onboarding_id);
CREATE INDEX IF NOT EXISTS idx_csob_comp_id ON cs_onboarding_blockers (company_id);
CREATE INDEX IF NOT EXISTS idx_csob_status ON cs_onboarding_blockers (status);
CREATE INDEX IF NOT EXISTS idx_csob_severity ON cs_onboarding_blockers (severity);

-- 6. Adoption Signals Table
CREATE TABLE IF NOT EXISTS cs_adoption_signals (
    id BIGSERIAL PRIMARY KEY,
    signal_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    signal_key VARCHAR(64) NOT NULL,
    signal_category VARCHAR(64) NOT NULL, -- COMPANY_SETUP, TEAM_ACTIVATION, JOB_CREATION, JOB_PUBLICATION, RECRUITMENT_WORKFLOW, PLATFORM_ENGAGEMENT, SUPPORT_READINESS
    source VARCHAR(64) NOT NULL DEFAULT 'AUTHORITATIVE_PERSISTED',
    value_numeric DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    metadata_json TEXT,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    ingested_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    idempotency_key VARCHAR(128) UNIQUE
);

CREATE INDEX IF NOT EXISTS idx_csas_comp_id ON cs_adoption_signals (company_id);
CREATE INDEX IF NOT EXISTS idx_csas_key ON cs_adoption_signals (signal_key);
CREATE INDEX IF NOT EXISTS idx_csas_category ON cs_adoption_signals (signal_category);
CREATE INDEX IF NOT EXISTS idx_csas_occurred ON cs_adoption_signals (occurred_at);

-- 7. Adoption Metric Snapshots Table
CREATE TABLE IF NOT EXISTS cs_adoption_metric_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    metric_key VARCHAR(64) NOT NULL,
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    metric_value DOUBLE PRECISION NOT NULL,
    calculation_version INTEGER NOT NULL DEFAULT 1,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csams_comp_metric ON cs_adoption_metric_snapshots (company_id, metric_key);
CREATE INDEX IF NOT EXISTS idx_csams_period ON cs_adoption_metric_snapshots (period_start, period_end);

-- 8. Proactive Support Rules Table
CREATE TABLE IF NOT EXISTS cs_proactive_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(64) NOT NULL UNIQUE,
    rule_key VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    signal_key VARCHAR(64) NOT NULL,
    operator VARCHAR(32) NOT NULL, -- GREATER_THAN, LESS_THAN, EQUALS, OVERDUE_DAYS, STALLED_DAYS
    threshold_value DOUBLE PRECISION NOT NULL,
    evaluation_window_days INTEGER NOT NULL DEFAULT 14,
    applicable_segment VARCHAR(32) DEFAULT 'ALL',
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM', -- LOW, MEDIUM, HIGH, CRITICAL
    recommendation_type VARCHAR(64) NOT NULL, -- OUTREACH_FOLLOW_UP, ONBOARDING_UNBLOCK, TRAINING_SESSION, EXECUTIVE_ESCALATION, TECHNICAL_ASSISTANCE
    cooldown_days INTEGER NOT NULL DEFAULT 7,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    rule_version INTEGER NOT NULL DEFAULT 1,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cspr_rule_key ON cs_proactive_rules (rule_key);
CREATE INDEX IF NOT EXISTS idx_cspr_enabled ON cs_proactive_rules (enabled);

-- 9. Proactive Support Recommendations Table
CREATE TABLE IF NOT EXISTS cs_proactive_recommendations (
    id BIGSERIAL PRIMARY KEY,
    recommendation_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id),
    onboarding_id VARCHAR(64),
    rule_id VARCHAR(64) NOT NULL REFERENCES cs_proactive_rules(rule_id),
    rule_key VARCHAR(64) NOT NULL,
    trigger_category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    detection_date TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    evidence_summary TEXT NOT NULL,
    explanation TEXT NOT NULL,
    recommended_action TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, DISMISSED
    assigned_owner_id BIGINT,
    assigned_owner_name VARCHAR(128),
    dismissal_reason TEXT,
    resolution_notes TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csrec_comp_id ON cs_proactive_recommendations (company_id);
CREATE INDEX IF NOT EXISTS idx_csrec_rule_id ON cs_proactive_recommendations (rule_id);
CREATE INDEX IF NOT EXISTS idx_csrec_status ON cs_proactive_recommendations (status);
CREATE INDEX IF NOT EXISTS idx_csrec_severity ON cs_proactive_recommendations (severity);
CREATE INDEX IF NOT EXISTS idx_csrec_owner ON cs_proactive_recommendations (assigned_owner_id);

-- 10. Adoption Evaluation Runs Table
CREATE TABLE IF NOT EXISTS cs_adoption_evaluation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL UNIQUE,
    run_type VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED', -- SCHEDULED, MANUAL
    total_companies_evaluated INTEGER NOT NULL DEFAULT 0,
    recommendations_generated INTEGER NOT NULL DEFAULT 0,
    failures_count INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'SUCCESS', -- SUCCESS, PARTIAL, FAILED
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    run_summary TEXT
);

CREATE INDEX IF NOT EXISTS idx_cser_run_id ON cs_adoption_evaluation_runs (run_id);
CREATE INDEX IF NOT EXISTS idx_cser_status ON cs_adoption_evaluation_runs (status);

-- ============================================================================
-- Baseline Seed Data for Templates and Proactive Rules
-- ============================================================================

-- Baseline Template: Enterprise Standard
INSERT INTO cs_onboarding_templates (template_id, name, description, applicable_segment, applicable_category, status, version, created_by_id)
VALUES (
    'TPL-ENTERPRISE-01',
    'Enterprise 30-Day Guided Onboarding',
    'Comprehensive enterprise onboarding workflow covering domain verification, recruiter activation, requisition calibration, and executive business alignment.',
    'ENTERPRISE',
    'ENTERPRISE',
    'PUBLISHED',
    1,
    1
) ON CONFLICT (template_id) DO NOTHING;

INSERT INTO cs_onboarding_template_milestones (milestone_def_id, template_id, title, description, display_order, required_flag, offset_days, category)
VALUES
    ('TPL-ENT-M1', 'TPL-ENTERPRISE-01', 'Company Profile & Domain Configuration', 'Configure corporate branding, career portal styling, and verified enterprise domains.', 1, TRUE, 2, 'SETUP'),
    ('TPL-ENT-M2', 'TPL-ENTERPRISE-01', 'Corporate Verification Review', 'Complete enterprise legal entity verification, business tax registry, and trust certifications.', 2, TRUE, 4, 'VERIFICATION'),
    ('TPL-ENT-M3', 'TPL-ENTERPRISE-01', 'Hiring Manager & Recruiter Activation', 'Invite corporate recruiters, configure department workspaces, and set RBAC permissions.', 3, TRUE, 7, 'TEAM'),
    ('TPL-ENT-M4', 'TPL-ENTERPRISE-01', 'Requisition Workflow & Pipeline Calibration', 'Set up hiring approval workflows, job templates, and custom application scoring stages.', 4, TRUE, 10, 'WORKFLOW'),
    ('TPL-ENT-M5', 'TPL-ENTERPRISE-01', 'First Job Publication & Quality Audit', 'Author and publish initial enterprise requisition with verified compensation and trust badges.', 5, TRUE, 14, 'ADOPTION'),
    ('TPL-ENT-M6', 'TPL-ENTERPRISE-01', 'Candidate Sourcing & Application Readiness', 'Verify candidate application inbound routing, automated reminders, and calendar synchronization.', 6, TRUE, 21, 'ADOPTION'),
    ('TPL-ENT-M7', 'TPL-ENTERPRISE-01', 'Executive Business Alignment & 30-Day Check-In', 'Conduct formal executive business review with CSM to assess early adoption and establish Q1 milestones.', 7, TRUE, 30, 'REVIEW')
ON CONFLICT (milestone_def_id) DO NOTHING;

-- Baseline Template: Mid-Market Rapid
INSERT INTO cs_onboarding_templates (template_id, name, description, applicable_segment, applicable_category, status, version, created_by_id)
VALUES (
    'TPL-MIDMARKET-01',
    'Mid-Market Rapid Onboarding',
    'Streamlined 14-day onboarding workflow focused on quick recruiter invitation, job publishing, and fast hiring start.',
    'MID_MARKET',
    'MID_MARKET',
    'PUBLISHED',
    1,
    1
) ON CONFLICT (template_id) DO NOTHING;

INSERT INTO cs_onboarding_template_milestones (milestone_def_id, template_id, title, description, display_order, required_flag, offset_days, category)
VALUES
    ('TPL-MM-M1', 'TPL-MIDMARKET-01', 'Company Profile & Logo Setup', 'Upload company logo, website, and company introduction.', 1, TRUE, 2, 'SETUP'),
    ('TPL-MM-M2', 'TPL-MIDMARKET-01', 'Team Members Invitation', 'Invite hiring team members and configure hiring roles.', 2, TRUE, 5, 'TEAM'),
    ('TPL-MM-M3', 'TPL-MIDMARKET-01', 'Job Publication & Application Setup', 'Publish first hiring requisition and test application reception.', 3, TRUE, 7, 'ADOPTION'),
    ('TPL-MM-M4', 'TPL-MIDMARKET-01', 'Two-Week Success Check-In', 'CSM follow-up call to review applicant flow and answer team questions.', 4, TRUE, 14, 'REVIEW')
ON CONFLICT (milestone_def_id) DO NOTHING;

-- Baseline Proactive Support Rules
INSERT INTO cs_proactive_rules (rule_id, rule_key, name, description, signal_key, operator, threshold_value, evaluation_window_days, severity, recommendation_type, cooldown_days, enabled, created_by_id)
VALUES
    ('RUL-ONB-OVERDUE', 'RULE_ONBOARDING_OVERDUE', 'Overdue Required Onboarding Milestone', 'Fires when a required onboarding milestone target date has passed without completion.', 'MILESTONE_OVERDUE_DAYS', 'OVERDUE_DAYS', 3.0, 14, 'HIGH', 'ONBOARDING_UNBLOCK', 7, TRUE, 1),
    ('RUL-ONB-BLOCKED', 'RULE_ONBOARDING_BLOCKED', 'Critical Onboarding Blocker Recorded', 'Fires when an onboarding blocker of HIGH or CRITICAL severity is opened.', 'ACTIVE_BLOCKER_SEVERITY', 'EQUALS', 1.0, 7, 'CRITICAL', 'ONBOARDING_UNBLOCK', 3, TRUE, 1),
    ('RUL-STALLED-PROG', 'RULE_STALLED_PROGRESS', 'Stalled Onboarding Progress', 'Fires when an active onboarding workflow has had 0 milestone completions in 10 or more days.', 'ONBOARDING_STALLED_DAYS', 'STALLED_DAYS', 10.0, 21, 'HIGH', 'OUTREACH_FOLLOW_UP', 7, TRUE, 1),
    ('RUL-NO-JOB-PUB', 'RULE_NO_JOB_PUBLISHED', 'No Job Published Within 14 Days', 'Fires when a verified company has published 0 jobs within 14 days of account activation.', 'PUBLISHED_JOBS_COUNT', 'LESS_THAN', 1.0, 14, 'MEDIUM', 'TRAINING_SESSION', 14, TRUE, 1),
    ('RUL-TEAM-INACTIVE', 'RULE_TEAM_INACTIVE', 'Inactive Recruiter Team', 'Fires when a company has 0 active team members 7 days after onboarding start.', 'ACTIVE_TEAM_MEMBERS', 'LESS_THAN', 1.0, 7, 'HIGH', 'TECHNICAL_ASSISTANCE', 7, TRUE, 1),
    ('RUL-HIGH-TICKETS', 'RULE_HIGH_TICKET_ESCALATIONS', 'Unresolved High-Severity Support Cases', 'Fires when a company has 2 or more unresolved high or critical priority support tickets.', 'UNRESOLVED_CRITICAL_TICKETS', 'GREATER_THAN', 1.0, 7, 'CRITICAL', 'EXECUTIVE_ESCALATION', 3, TRUE, 1),
    ('RUL-AT-RISK-REL', 'RULE_AT_RISK_RELATIONSHIP', 'Customer Success Relationship Flagged At-Risk', 'Fires when Module 86 customer success relationship status or health is AT_RISK or CRITICAL.', 'RELATIONSHIP_HEALTH_FLAG', 'EQUALS', 1.0, 7, 'HIGH', 'OUTREACH_FOLLOW_UP', 7, TRUE, 1)
ON CONFLICT (rule_key) DO NOTHING;

