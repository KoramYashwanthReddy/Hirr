-- ======================================================================================
-- V130_1__recommendation_governance_and_quality.sql
-- HirrApp Module 32: Recommendation Governance, Quality Evaluation & Operational Fairness
-- ======================================================================================

-- 1. Evaluation Runs Table
CREATE TABLE IF NOT EXISTS recommendation_evaluation_runs (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id VARCHAR(64) NOT NULL UNIQUE,
    scope VARCHAR(32) NOT NULL,
    tenant_id BIGINT,
    metric_definitions_version VARCHAR(32) NOT NULL DEFAULT 'v1.0',
    recommendation_rule_version VARCHAR(32) NOT NULL DEFAULT 'v1.0-deterministic',
    window_start TIMESTAMP NOT NULL,
    window_end TIMESTAMP NOT NULL,
    eligible_records_count BIGINT NOT NULL DEFAULT 0,
    evaluated_records_count BIGINT NOT NULL DEFAULT 0,
    excluded_records_count BIGINT NOT NULL DEFAULT 0,
    feedback_coverage_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    positive_feedback_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    dismissal_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    action_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    stale_recommendation_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    explanation_completeness_rate DOUBLE PRECISION NOT NULL DEFAULT 100.0,
    data_quality_failure_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    duplicate_recommendation_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    execution_summary VARCHAR(1000),
    triggered_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_eval_run_id ON recommendation_evaluation_runs (evaluation_id);
CREATE INDEX IF NOT EXISTS idx_rec_eval_scope_tenant ON recommendation_evaluation_runs (scope, tenant_id);
CREATE INDEX IF NOT EXISTS idx_rec_eval_status_created ON recommendation_evaluation_runs (status, created_at);

-- 2. Governance Findings Table
CREATE TABLE IF NOT EXISTS recommendation_governance_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_id VARCHAR(64) NOT NULL UNIQUE,
    evaluation_run_id VARCHAR(64),
    company_id BIGINT,
    finding_type VARCHAR(40) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    title VARCHAR(255) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    impact_assessment VARCHAR(1000),
    recommended_remediation VARCHAR(1000),
    reviewed_by VARCHAR(100),
    review_notes VARCHAR(2000),
    reviewed_at TIMESTAMP,
    resolved_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_finding_id ON recommendation_governance_findings (finding_id);
CREATE INDEX IF NOT EXISTS idx_rec_finding_eval_run ON recommendation_governance_findings (evaluation_run_id);
CREATE INDEX IF NOT EXISTS idx_rec_finding_status_sev ON recommendation_governance_findings (review_status, severity);
CREATE INDEX IF NOT EXISTS idx_rec_finding_company ON recommendation_governance_findings (company_id);

-- 3. Fairness Assessments Table (Operational Disparity)
CREATE TABLE IF NOT EXISTS recommendation_fairness_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(64) NOT NULL UNIQUE,
    evaluation_run_id VARCHAR(64),
    company_id BIGINT,
    methodology_version VARCHAR(32) NOT NULL DEFAULT 'v1.0-operational-disparity',
    operational_group_dimension VARCHAR(40) NOT NULL,
    operational_group_value VARCHAR(100) NOT NULL,
    eligible_count BIGINT NOT NULL DEFAULT 0,
    evaluated_count BIGINT NOT NULL DEFAULT 0,
    action_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    dismissal_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    stale_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    explanation_completeness_rate DOUBLE PRECISION NOT NULL DEFAULT 100.0,
    disparity_index DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    findings_summary VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_fairness_assessment_id ON recommendation_fairness_assessments (assessment_id);
CREATE INDEX IF NOT EXISTS idx_rec_fairness_eval_run ON recommendation_fairness_assessments (evaluation_run_id);
CREATE INDEX IF NOT EXISTS idx_rec_fairness_dimension ON recommendation_fairness_assessments (operational_group_dimension, operational_group_value);

-- 4. Governance Audit Trail Table
CREATE TABLE IF NOT EXISTS recommendation_governance_audits (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    tenant_id BIGINT,
    details VARCHAR(2000),
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_gov_audit_action_time ON recommendation_governance_audits (action, timestamp);
CREATE INDEX IF NOT EXISTS idx_rec_gov_audit_entity ON recommendation_governance_audits (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_rec_gov_audit_tenant ON recommendation_governance_audits (tenant_id, timestamp);

