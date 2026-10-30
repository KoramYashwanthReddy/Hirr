-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V110.1
-- DOMAIN: TRUST_AND_SAFETY_NETWORK
-- DESCRIPTION: Module 46 - Verified Employer & Job Authenticity Trust Network
-- AUTHOR: HirrApp Database Engineering Team
-- ============================================================================

-- 1. Ensure Partial Performance Indexes for Active Moderation Queues
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_pending_queue 
    ON employer_verification_requests (created_at ASC) 
    WHERE status = 'PENDING_REVIEW';

CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_triage_queue 
    ON job_fraud_reports (created_at ASC) 
    WHERE status IN ('SUBMITTED', 'UNDER_INVESTIGATION', 'ACTION_REQUIRED');

CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_review_queue 
    ON job_risk_assessments (assessment_timestamp DESC) 
    WHERE requires_review = TRUE;

-- 2. Index on Job Postings for Moderation and Verification Filtering
CREATE INDEX IF NOT EXISTS idx_job_postings_approval_status 
    ON job_postings (approval_status);

CREATE INDEX IF NOT EXISTS idx_job_postings_company_approval 
    ON job_postings (company_id, approval_status, status);

-- 3. Add Helpful Descriptions / Comments for Enterprise Governance
COMMENT ON TABLE employer_verification_requests IS 'Audit-grade employer identity and credentials verification queue with separation of duties enforcement';
COMMENT ON TABLE job_fraud_reports IS 'Candidate-submitted job fraud reports with confidential reporter protections and triage workflows';
COMMENT ON TABLE job_risk_assessments IS 'Rule-based explainable job risk evaluations and human moderation overrides';

