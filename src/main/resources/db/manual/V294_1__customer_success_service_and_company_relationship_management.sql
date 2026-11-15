-- ============================================================================
-- V294_1__customer_success_service_and_company_relationship_management.sql
-- HirrApp — Module 86: Customer Success Service & Company Relationship Management
-- Phase 18: Customer Success & Quality Assurance
-- ============================================================================

-- 1. Company Relationships Table
CREATE TABLE IF NOT EXISTS cs_company_relationships (
    id BIGSERIAL PRIMARY KEY,
    relationship_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL UNIQUE,
    company_name VARCHAR(255) NOT NULL,
    relationship_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, AT_RISK, DORMANT, OFFBOARDED
    segment VARCHAR(32) NOT NULL DEFAULT 'MID_MARKET', -- ENTERPRISE, MID_MARKET, SMB, STARTUP
    tier VARCHAR(32) DEFAULT 'STANDARD', -- TIER_1, TIER_2, TIER_3, STANDARD, PREMIUM, PLATINUM
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL', -- LOW, NORMAL, HIGH, CRITICAL
    health_status VARCHAR(32) NOT NULL DEFAULT 'HEALTHY', -- HEALTHY, NEEDS_ATTENTION, AT_RISK, CRITICAL, UNKNOWN
    assigned_owner_id BIGINT,
    assigned_owner_name VARCHAR(128),
    assigned_owner_email VARCHAR(128),
    relationship_start_date TIMESTAMP WITHOUT TIME ZONE DEFAULT NOW(),
    last_interaction_at TIMESTAMP WITHOUT TIME ZONE,
    next_follow_up_at TIMESTAMP WITHOUT TIME ZONE,
    relationship_summary TEXT,
    current_objectives_summary TEXT,
    relationship_risks_summary TEXT,
    internal_operational_notes TEXT,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cscr_rel_id ON cs_company_relationships (relationship_id);
CREATE INDEX IF NOT EXISTS idx_cscr_comp_id ON cs_company_relationships (company_id);
CREATE INDEX IF NOT EXISTS idx_cscr_rel_status ON cs_company_relationships (relationship_status);
CREATE INDEX IF NOT EXISTS idx_cscr_segment ON cs_company_relationships (segment);
CREATE INDEX IF NOT EXISTS idx_cscr_priority ON cs_company_relationships (priority);
CREATE INDEX IF NOT EXISTS idx_cscr_health ON cs_company_relationships (health_status);
CREATE INDEX IF NOT EXISTS idx_cscr_owner_id ON cs_company_relationships (assigned_owner_id);
CREATE INDEX IF NOT EXISTS idx_cscr_next_follow_up ON cs_company_relationships (next_follow_up_at);
CREATE INDEX IF NOT EXISTS idx_cscr_created_at ON cs_company_relationships (created_at DESC);

-- 2. Relationship Ownership History Table
CREATE TABLE IF NOT EXISTS cs_relationship_ownership_history (
    id BIGSERIAL PRIMARY KEY,
    history_id VARCHAR(64) NOT NULL UNIQUE,
    relationship_id VARCHAR(64) NOT NULL,
    previous_owner_id BIGINT,
    previous_owner_name VARCHAR(128),
    new_owner_id BIGINT NOT NULL,
    new_owner_name VARCHAR(128) NOT NULL,
    reassigned_by_id BIGINT NOT NULL,
    reassigned_by_name VARCHAR(128) NOT NULL,
    reassignment_reason TEXT,
    reassigned_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csroh_rel_id ON cs_relationship_ownership_history (relationship_id);
CREATE INDEX IF NOT EXISTS idx_csroh_new_owner ON cs_relationship_ownership_history (new_owner_id);
CREATE INDEX IF NOT EXISTS idx_csroh_reassigned_at ON cs_relationship_ownership_history (reassigned_at DESC);

-- 3. Customer Objectives Table
CREATE TABLE IF NOT EXISTS cs_customer_objectives (
    id BIGSERIAL PRIMARY KEY,
    objective_id VARCHAR(64) NOT NULL UNIQUE,
    relationship_id VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'NOT_STARTED', -- NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL', -- LOW, NORMAL, HIGH, CRITICAL
    target_date TIMESTAMP WITHOUT TIME ZONE,
    assigned_owner_id BIGINT,
    assigned_owner_name VARCHAR(128),
    completion_notes TEXT,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cso_obj_id ON cs_customer_objectives (objective_id);
CREATE INDEX IF NOT EXISTS idx_cso_rel_id ON cs_customer_objectives (relationship_id);
CREATE INDEX IF NOT EXISTS idx_cso_comp_id ON cs_customer_objectives (company_id);
CREATE INDEX IF NOT EXISTS idx_cso_status ON cs_customer_objectives (status);
CREATE INDEX IF NOT EXISTS idx_cso_target_date ON cs_customer_objectives (target_date);

-- 4. Customer Interactions Timeline Table
CREATE TABLE IF NOT EXISTS cs_customer_interactions (
    id BIGSERIAL PRIMARY KEY,
    interaction_id VARCHAR(64) NOT NULL UNIQUE,
    relationship_id VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    interaction_type VARCHAR(64) NOT NULL, -- CUSTOMER_MEETING, CUSTOMER_CALL, CUSTOMER_EMAIL, SUPPORT_REVIEW, BUSINESS_REVIEW, INTERNAL_REVIEW, FOLLOW_UP, GENERAL_NOTE
    subject VARCHAR(255) NOT NULL,
    summary TEXT NOT NULL,
    internal_notes TEXT,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    recorded_by_id BIGINT NOT NULL,
    recorded_by_name VARCHAR(128) NOT NULL,
    visibility VARCHAR(32) NOT NULL DEFAULT 'INTERNAL_ONLY', -- INTERNAL_ONLY, RESTRICTED_LEADERSHIP
    related_ticket_reference VARCHAR(64),
    related_objective_id VARCHAR(64),
    follow_up_required BOOLEAN NOT NULL DEFAULT FALSE,
    follow_up_date TIMESTAMP WITHOUT TIME ZONE,
    follow_up_owner_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csi_int_id ON cs_customer_interactions (interaction_id);
CREATE INDEX IF NOT EXISTS idx_csi_rel_id ON cs_customer_interactions (relationship_id);
CREATE INDEX IF NOT EXISTS idx_csi_comp_id ON cs_customer_interactions (company_id);
CREATE INDEX IF NOT EXISTS idx_csi_type ON cs_customer_interactions (interaction_type);
CREATE INDEX IF NOT EXISTS idx_csi_occurred_at ON cs_customer_interactions (occurred_at DESC);

-- 5. Relationship Health Assessments Table
CREATE TABLE IF NOT EXISTS cs_relationship_health_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(64) NOT NULL UNIQUE,
    relationship_id VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    health_status VARCHAR(32) NOT NULL, -- HEALTHY, NEEDS_ATTENTION, AT_RISK, CRITICAL, UNKNOWN
    assessment_source VARCHAR(32) NOT NULL DEFAULT 'MANUAL', -- MANUAL, RULE_DERIVED, SYSTEM_AGGREGATED
    assessment_summary TEXT NOT NULL,
    contributing_factors TEXT,
    recommended_follow_up TEXT,
    assessed_by_id BIGINT NOT NULL,
    assessed_by_name VARCHAR(128) NOT NULL,
    assessed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csha_assess_id ON cs_relationship_health_assessments (assessment_id);
CREATE INDEX IF NOT EXISTS idx_csha_rel_id ON cs_relationship_health_assessments (relationship_id);
CREATE INDEX IF NOT EXISTS idx_csha_comp_id ON cs_relationship_health_assessments (company_id);
CREATE INDEX IF NOT EXISTS idx_csha_health_status ON cs_relationship_health_assessments (health_status);
CREATE INDEX IF NOT EXISTS idx_csha_assessed_at ON cs_relationship_health_assessments (assessed_at DESC);

-- 6. Relationship Risks Table
CREATE TABLE IF NOT EXISTS cs_relationship_risks (
    id BIGSERIAL PRIMARY KEY,
    risk_id VARCHAR(64) NOT NULL UNIQUE,
    relationship_id VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    risk_category VARCHAR(64) NOT NULL, -- ADOPTION_CONCERN, SUPPORT_EXPERIENCE, COMMUNICATION_GAP, SUBSCRIPTION_CONTINUITY, RELATIONSHIP_ENGAGEMENT, OTHER
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM', -- LOW, MEDIUM, HIGH, CRITICAL
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, IN_PROGRESS, MITIGATED, RESOLVED, ACCEPTED
    assigned_owner_id BIGINT,
    assigned_owner_name VARCHAR(128),
    identified_date TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    target_resolution_date TIMESTAMP WITHOUT TIME ZONE,
    mitigation_plan TEXT,
    resolution_summary TEXT,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csrr_risk_id ON cs_relationship_risks (risk_id);
CREATE INDEX IF NOT EXISTS idx_csrr_rel_id ON cs_relationship_risks (relationship_id);
CREATE INDEX IF NOT EXISTS idx_csrr_comp_id ON cs_relationship_risks (company_id);
CREATE INDEX IF NOT EXISTS idx_csrr_status ON cs_relationship_risks (status);
CREATE INDEX IF NOT EXISTS idx_csrr_severity ON cs_relationship_risks (severity);

-- 7. Customer Follow-Up Activities Table
CREATE TABLE IF NOT EXISTS cs_customer_follow_up_activities (
    id BIGSERIAL PRIMARY KEY,
    activity_id VARCHAR(64) NOT NULL UNIQUE,
    relationship_id VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    assigned_owner_id BIGINT NOT NULL,
    assigned_owner_name VARCHAR(128),
    due_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL', -- LOW, NORMAL, HIGH, CRITICAL
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, IN_PROGRESS, COMPLETED, CANCELLED
    related_objective_id VARCHAR(64),
    related_interaction_id VARCHAR(64),
    completion_notes TEXT,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_csfa_act_id ON cs_customer_follow_up_activities (activity_id);
CREATE INDEX IF NOT EXISTS idx_csfa_rel_id ON cs_customer_follow_up_activities (relationship_id);
CREATE INDEX IF NOT EXISTS idx_csfa_comp_id ON cs_customer_follow_up_activities (company_id);
CREATE INDEX IF NOT EXISTS idx_csfa_due_date ON cs_customer_follow_up_activities (due_date);
CREATE INDEX IF NOT EXISTS idx_csfa_status ON cs_customer_follow_up_activities (status);

-- Baseline Seed Data
INSERT INTO cs_company_relationships (
    relationship_id, company_id, company_name, relationship_status, segment, tier,
    priority, health_status, assigned_owner_id, assigned_owner_name, assigned_owner_email,
    relationship_summary, current_objectives_summary, created_by_user_id, updated_by_user_id
) VALUES (
    'CSR-1001', 1, 'Acme Global Corp', 'ACTIVE', 'ENTERPRISE', 'PLATINUM',
    'HIGH', 'HEALTHY', 2, 'Senior CSM Lead', 'csm@hyrrapp.internal',
    'Enterprise customer relationship managing primary recruitment and talent cloud pipeline.',
    'Increase team candidate interview velocity and adopt automated scheduling.',
    1, 1
)
ON CONFLICT (relationship_id) DO NOTHING;

INSERT INTO cs_customer_objectives (
    objective_id, relationship_id, company_id, title, description,
    status, priority, target_date, assigned_owner_id, assigned_owner_name, created_by_id
) VALUES (
    'OBJ-1001', 'CSR-1001', 1, 'Accelerate Recruiter Ingestion Pipeline',
    'Support 50+ monthly job postings with automated screening and interview calendar coordination.',
    'IN_PROGRESS', 'HIGH', NOW() + INTERVAL '30 days', 2, 'Senior CSM Lead', 1
)
ON CONFLICT (objective_id) DO NOTHING;

INSERT INTO cs_customer_interactions (
    interaction_id, relationship_id, company_id, interaction_type, subject,
    summary, occurred_at, recorded_by_id, recorded_by_name, visibility, follow_up_required
) VALUES (
    'INT-1001', 'CSR-1001', 1, 'BUSINESS_REVIEW', 'Quarterly Executive Relationship Review',
    'Reviewed enterprise adoption metrics, verified platform responsiveness, and scheduled follow-up on advanced pipeline integrations.',
    NOW() - INTERVAL '2 days', 2, 'Senior CSM Lead', 'INTERNAL_ONLY', TRUE
)
ON CONFLICT (interaction_id) DO NOTHING;

INSERT INTO cs_relationship_health_assessments (
    assessment_id, relationship_id, company_id, health_status, assessment_source,
    assessment_summary, contributing_factors, recommended_follow_up, assessed_by_id, assessed_by_name
) VALUES (
    'HLT-1001', 'CSR-1001', 1, 'HEALTHY', 'MANUAL',
    'Active usage across recruiting team with stable support ticket volume and positive sentiment.',
    'Consistent weekly logins, zero critical escalated tickets, on-time invoice settlements',
    'Conduct bi-weekly check-in with VP of Talent Acquisition', 2, 'Senior CSM Lead'
)
ON CONFLICT (assessment_id) DO NOTHING;
