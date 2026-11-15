-- V229_1: Enterprise Support Requirements & End-to-End Workflow Specification
-- Module 2: Requirements catalog, role-permission matrix, workflow catalog, and decision register

CREATE TABLE IF NOT EXISTS support_requirements (
    id BIGSERIAL PRIMARY KEY,
    req_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    category VARCHAR(64) NOT NULL,
    business_objective TEXT NOT NULL,
    priority VARCHAR(32) NOT NULL,
    responsible_domain VARCHAR(128) NOT NULL,
    relevant_actors VARCHAR(255) NOT NULL,
    preconditions TEXT,
    expected_behavior TEXT NOT NULL,
    expected_outcome TEXT NOT NULL,
    dependencies VARCHAR(500),
    security_considerations TEXT,
    acceptance_criteria TEXT NOT NULL,
    verification_method VARCHAR(128) NOT NULL,
    primary_module VARCHAR(128) NOT NULL,
    supporting_modules VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'SPECIFIED',
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sr_req_id ON support_requirements (req_id);
CREATE INDEX IF NOT EXISTS idx_sr_category ON support_requirements (category);
CREATE INDEX IF NOT EXISTS idx_sr_priority ON support_requirements (priority);
CREATE INDEX IF NOT EXISTS idx_sr_status ON support_requirements (status);
CREATE INDEX IF NOT EXISTS idx_sr_primary_module ON support_requirements (primary_module);

CREATE TABLE IF NOT EXISTS support_workflows (
    id BIGSERIAL PRIMARY KEY,
    workflow_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    participating_roles VARCHAR(255) NOT NULL,
    preconditions TEXT NOT NULL,
    steps TEXT NOT NULL,
    business_rules TEXT NOT NULL,
    required_permissions VARCHAR(255) NOT NULL,
    expected_outcomes TEXT NOT NULL,
    error_paths TEXT NOT NULL,
    related_modules VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sw_workflow_id ON support_workflows (workflow_id);
CREATE INDEX IF NOT EXISTS idx_sw_category ON support_workflows (category);

CREATE TABLE IF NOT EXISTS support_role_permissions (
    id BIGSERIAL PRIMARY KEY,
    role_name VARCHAR(64) NOT NULL,
    role_type VARCHAR(32) NOT NULL,
    capability VARCHAR(128) NOT NULL,
    domain VARCHAR(64) NOT NULL,
    permission_state VARCHAR(32) NOT NULL,
    resource_scope VARCHAR(128) NOT NULL,
    ownership_conditions TEXT,
    additional_approvals VARCHAR(255),
    prohibited_actions TEXT NOT NULL,
    audit_requirements TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_srp_role_name ON support_role_permissions (role_name);
CREATE INDEX IF NOT EXISTS idx_srp_domain ON support_role_permissions (domain);
CREATE INDEX IF NOT EXISTS idx_srp_state ON support_role_permissions (permission_state);

CREATE TABLE IF NOT EXISTS support_decision_register (
    id BIGSERIAL PRIMARY KEY,
    decision_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    impact TEXT NOT NULL,
    affected_requirements VARCHAR(255) NOT NULL,
    options_considered TEXT NOT NULL,
    next_action TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sdr_decision_id ON support_decision_register (decision_id);
CREATE INDEX IF NOT EXISTS idx_sdr_status ON support_decision_register (status);

