-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V227.1
-- DOMAIN: TRUSTED_JOB_SEARCH_POST_LAUNCH_AND_CONTINUOUS_IMPROVEMENT
-- MODULE: 50 - Post-Launch Metrics, Candidate Experience, Defect Remediation & Continuous Improvement Approval
-- AUTHOR: HirrApp Enterprise Engineering & Quality Architecture
-- ==============================================================================

-- 1. CANDIDATE EXPERIENCE FEEDBACK TABLE
CREATE TABLE IF NOT EXISTS candidate_experience_feedbacks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    category VARCHAR(50) NOT NULL,
    rating INT NOT NULL CHECK (rating >= 1 AND rating <= 5),
    workflow_stage VARCHAR(50) NOT NULL,
    job_id BIGINT,
    feedback_text VARCHAR(1000),
    issue_ref VARCHAR(100),
    review_status VARCHAR(30) NOT NULL DEFAULT 'NEW',
    review_notes VARCHAR(1000),
    reviewed_by VARCHAR(100),
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_cef_review_status CHECK (review_status IN ('NEW', 'TRIAGED', 'ACTIONED', 'DISMISSED')),
    CONSTRAINT fk_cef_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_cef_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_cef_user_id ON candidate_experience_feedbacks (user_id);
CREATE INDEX IF NOT EXISTS idx_cef_category ON candidate_experience_feedbacks (category);
CREATE INDEX IF NOT EXISTS idx_cef_review_status ON candidate_experience_feedbacks (review_status);
CREATE INDEX IF NOT EXISTS idx_cef_created_at ON candidate_experience_feedbacks (created_at DESC);

-- 2. TRUSTED JOB SEARCH DEFECTS TABLE
CREATE TABLE IF NOT EXISTS trusted_job_search_defects (
    id BIGSERIAL PRIMARY KEY,
    defect_ref VARCHAR(50) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    category VARCHAR(50) NOT NULL,
    severity VARCHAR(30) NOT NULL,
    priority VARCHAR(30) NOT NULL,
    affected_module VARCHAR(100) NOT NULL,
    environment VARCHAR(50) NOT NULL DEFAULT 'PRODUCTION',
    reproduction_steps VARCHAR(2000),
    expected_behavior VARCHAR(1000),
    actual_behavior VARCHAR(1000),
    evidence_reference VARCHAR(500),
    reporter_email VARCHAR(150) NOT NULL,
    assigned_to VARCHAR(150),
    status VARCHAR(50) NOT NULL DEFAULT 'OPEN',
    resolution_details VARCHAR(2000),
    verification_notes VARCHAR(1000),
    verified_by VARCHAR(150),
    verified_at TIMESTAMP,
    closed_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_tjsd_severity CHECK (severity IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW')),
    CONSTRAINT chk_tjsd_priority CHECK (priority IN ('P0', 'P1', 'P2', 'P3')),
    CONSTRAINT chk_tjsd_status CHECK (status IN ('OPEN', 'TRIAGED', 'IN_PROGRESS', 'FIXED_PENDING_VERIFICATION', 'VERIFIED', 'CLOSED', 'REOPENED', 'DEFERRED'))
);

CREATE INDEX IF NOT EXISTS idx_tjsd_ref ON trusted_job_search_defects (defect_ref);
CREATE INDEX IF NOT EXISTS idx_tjsd_status ON trusted_job_search_defects (status);
CREATE INDEX IF NOT EXISTS idx_tjsd_severity ON trusted_job_search_defects (severity);
CREATE INDEX IF NOT EXISTS idx_tjsd_priority ON trusted_job_search_defects (priority);
CREATE INDEX IF NOT EXISTS idx_tjsd_created_at ON trusted_job_search_defects (created_at DESC);

-- 3. TRUSTED JOB SEARCH DEFECT AUDITS TABLE
CREATE TABLE IF NOT EXISTS trusted_job_search_defect_audits (
    id BIGSERIAL PRIMARY KEY,
    defect_id BIGINT NOT NULL,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    changed_by VARCHAR(150) NOT NULL,
    action_note VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tjsda_defect FOREIGN KEY (defect_id) REFERENCES trusted_job_search_defects(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tjsda_defect_id ON trusted_job_search_defect_audits (defect_id, created_at DESC);

-- 4. CONTINUOUS IMPROVEMENT PROPOSALS TABLE
CREATE TABLE IF NOT EXISTS continuous_improvement_proposals (
    id BIGSERIAL PRIMARY KEY,
    proposal_ref VARCHAR(50) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    problem_statement VARCHAR(4000) NOT NULL,
    supporting_evidence VARCHAR(2000) NOT NULL,
    affected_functionality VARCHAR(100) NOT NULL,
    expected_benefit VARCHAR(2000) NOT NULL,
    proposed_change VARCHAR(4000) NOT NULL,
    risk_assessment VARCHAR(2000) NOT NULL,
    acceptance_criteria VARCHAR(2000) NOT NULL,
    author_email VARCHAR(150) NOT NULL,
    reviewer_email VARCHAR(150),
    decision_rationale VARCHAR(2000),
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    implementation_reference VARCHAR(500),
    validation_outcome VARCHAR(2000),
    reviewed_at TIMESTAMP,
    completed_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_cip_status CHECK (status IN ('DRAFT', 'SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'DEFERRED', 'IN_PROGRESS', 'IMPLEMENTED', 'VALIDATION_PENDING', 'COMPLETED'))
);

CREATE INDEX IF NOT EXISTS idx_cip_ref ON continuous_improvement_proposals (proposal_ref);
CREATE INDEX IF NOT EXISTS idx_cip_status ON continuous_improvement_proposals (status);
CREATE INDEX IF NOT EXISTS idx_cip_author ON continuous_improvement_proposals (author_email);
CREATE INDEX IF NOT EXISTS idx_cip_created_at ON continuous_improvement_proposals (created_at DESC);

-- 5. CONTINUOUS IMPROVEMENT PROPOSAL AUDITS TABLE
CREATE TABLE IF NOT EXISTS continuous_improvement_proposal_audits (
    id BIGSERIAL PRIMARY KEY,
    proposal_id BIGINT NOT NULL,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    actor_email VARCHAR(150) NOT NULL,
    decision_rationale VARCHAR(2000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipa_proposal FOREIGN KEY (proposal_id) REFERENCES continuous_improvement_proposals(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cipa_proposal_id ON continuous_improvement_proposal_audits (proposal_id, created_at DESC);

