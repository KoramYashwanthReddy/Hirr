-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V223.1
-- DOMAIN: TRUSTED_JOB_SEARCH_RESPONSIVENESS
-- DESCRIPTION: Module 37 - Recruiter Response Commitments & Pre-Application Responsiveness Signals
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

CREATE TABLE IF NOT EXISTS recruiter_response_commitments (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    job_id BIGINT,
    commitment_scope VARCHAR(20) NOT NULL,
    expected_duration_value INT NOT NULL,
    expected_duration_unit VARCHAR(20) NOT NULL,
    candidate_explanation TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_to TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_rrc_duration_val CHECK (expected_duration_value > 0),
    CONSTRAINT chk_rrc_scope CHECK (commitment_scope IN ('COMPANY', 'JOB')),
    CONSTRAINT chk_rrc_unit CHECK (expected_duration_unit IN ('HOURS', 'BUSINESS_DAYS', 'CALENDAR_DAYS')),
    CONSTRAINT chk_rrc_status CHECK (status IN ('DRAFT', 'ACTIVE', 'EXPIRED', 'WITHDRAWN')),
    CONSTRAINT fk_rrc_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_rrc_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_rrc_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_rrc_company_status ON recruiter_response_commitments (company_id, status);
CREATE INDEX IF NOT EXISTS idx_rrc_job_status ON recruiter_response_commitments (job_id, status);
CREATE INDEX IF NOT EXISTS idx_rrc_scope ON recruiter_response_commitments (commitment_scope);
CREATE INDEX IF NOT EXISTS idx_rrc_effective ON recruiter_response_commitments (effective_from, effective_to);

COMMENT ON TABLE recruiter_response_commitments IS 'Pre-application employer and job-level recruiter response commitments';
COMMENT ON COLUMN recruiter_response_commitments.company_id IS 'Target hiring company owner';
COMMENT ON COLUMN recruiter_response_commitments.job_id IS 'Specific job posting reference if job-scoped, null if company-wide';
COMMENT ON COLUMN recruiter_response_commitments.commitment_scope IS 'Scope of commitment: COMPANY or JOB';
COMMENT ON COLUMN recruiter_response_commitments.expected_duration_value IS 'Number of units (e.g. 2, 3, 5)';
COMMENT ON COLUMN recruiter_response_commitments.expected_duration_unit IS 'Time unit: HOURS, BUSINESS_DAYS, or CALENDAR_DAYS';
COMMENT ON COLUMN recruiter_response_commitments.candidate_explanation IS 'Candidate-visible transparent explanation of the response expectation';
COMMENT ON COLUMN recruiter_response_commitments.status IS 'Lifecycle state: DRAFT, ACTIVE, EXPIRED, WITHDRAWN';

