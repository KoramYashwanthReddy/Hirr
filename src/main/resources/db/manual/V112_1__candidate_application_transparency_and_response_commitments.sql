-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V112.1
-- DOMAIN: RECRUITMENT_APPLICATION_TRANSPARENCY
-- DESCRIPTION: Module 48 - Candidate Application Transparency & Response Commitments
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

CREATE TABLE IF NOT EXISTS application_response_commitments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    created_by_user_id BIGINT,
    commitment_type VARCHAR(50) NOT NULL,
    expected_response_date TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'UPCOMING',
    candidate_explanation TEXT NOT NULL,
    revision_reason TEXT,
    previous_expected_date TIMESTAMP WITH TIME ZONE,
    revision_count INT NOT NULL DEFAULT 0,
    met_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_resp_commitments_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_app_resp_commitments_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_app_id
    ON application_response_commitments(application_id);

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_comp_status
    ON application_response_commitments(company_id, status);

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_expected_date
    ON application_response_commitments(expected_response_date);

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_app_created
    ON application_response_commitments(application_id, created_at DESC);

COMMENT ON TABLE application_response_commitments IS 'Structured employer response commitments for candidate application transparency';
COMMENT ON COLUMN application_response_commitments.application_id IS 'Target job application reference';
COMMENT ON COLUMN application_response_commitments.company_id IS 'Hiring organization owner for multi-tenant isolation';
COMMENT ON COLUMN application_response_commitments.commitment_type IS 'Category of commitment: APPLICATION_SCREENING, INTERVIEW_FEEDBACK, FINAL_DECISION, OFFER_DELIVERY, GENERAL_UPDATE';
COMMENT ON COLUMN application_response_commitments.expected_response_date IS 'Guaranteed or expected response deadline';
COMMENT ON COLUMN application_response_commitments.status IS 'Lifecycle state: UPCOMING, MET, OVERDUE, REVISED, CANCELLED';
COMMENT ON COLUMN application_response_commitments.candidate_explanation IS 'Candidate-visible neutral explanation of commitment';
COMMENT ON COLUMN application_response_commitments.revision_reason IS 'Auditable justification if commitment deadline was revised';

