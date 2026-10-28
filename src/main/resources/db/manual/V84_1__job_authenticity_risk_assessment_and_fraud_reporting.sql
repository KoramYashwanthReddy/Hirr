-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V84.1
-- DOMAIN: JOB_AUTHENTICITY_AND_TRUST_SAFETY
-- DESCRIPTION: Module 29 - Job Authenticity, Risk Assessment, Fraud Reporting & Compliance
-- AUTHOR: HirrApp Database Engineering Team
-- ============================================================================

-- 1. Create table for Explainable Job Risk Assessments
CREATE TABLE IF NOT EXISTS job_risk_assessments (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    rule_set_version VARCHAR(50) NOT NULL DEFAULT 'v1.0',
    assessment_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    trigger_reason VARCHAR(255),
    risk_level VARCHAR(50) NOT NULL,
    risk_score INT NOT NULL DEFAULT 0,
    requires_review BOOLEAN NOT NULL DEFAULT FALSE,
    triggered_rules_json TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'EVALUATED',
    is_overridden BOOLEAN NOT NULL DEFAULT FALSE,
    overridden_by VARCHAR(255),
    override_reason VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_job_id ON job_risk_assessments(job_id);
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_risk_level ON job_risk_assessments(risk_level);
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_requires_review ON job_risk_assessments(requires_review);
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_status ON job_risk_assessments(status);
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_timestamp ON job_risk_assessments(assessment_timestamp DESC);

-- 2. Create table for Structured Job Fraud Reports
CREATE TABLE IF NOT EXISTS job_fraud_reports (
    id BIGSERIAL PRIMARY KEY,
    report_code VARCHAR(64) NOT NULL UNIQUE,
    job_id BIGINT NOT NULL,
    reporter_user_id BIGINT,
    reporter_email VARCHAR(255),
    category VARCHAR(100) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    evidence_url VARCHAR(1000),
    status VARCHAR(50) NOT NULL DEFAULT 'SUBMITTED',
    assigned_to VARCHAR(255),
    resolution_category VARCHAR(100),
    reviewer_notes VARCHAR(2000),
    resolved_by VARCHAR(255),
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_job_id ON job_fraud_reports(job_id);
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_reporter_user_id ON job_fraud_reports(reporter_user_id);
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_status ON job_fraud_reports(status);
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_category ON job_fraud_reports(category);
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_created_at ON job_fraud_reports(created_at DESC);

-- 3. Create table for Employer Verification Requests & Evidence
CREATE TABLE IF NOT EXISTS employer_verification_requests (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    user_id BIGINT,
    company_name VARCHAR(255),
    business_registration_number VARCHAR(100),
    official_website VARCHAR(500),
    official_email VARCHAR(255),
    contact_phone VARCHAR(50),
    document_url VARCHAR(1000),
    document_type VARCHAR(100),
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewed_by VARCHAR(255),
    review_notes VARCHAR(2000),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_emp_verif_req_company_id ON employer_verification_requests(company_id);
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_user_id ON employer_verification_requests(user_id);
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_status ON employer_verification_requests(status);
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_created_at ON employer_verification_requests(created_at DESC);
