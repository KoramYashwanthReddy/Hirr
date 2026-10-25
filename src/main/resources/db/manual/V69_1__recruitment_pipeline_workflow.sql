-- =========================================================================
-- HIRRAPP MODULE 22: RECRUITMENT PIPELINE AND CANDIDATE WORKFLOW MIGRATION
-- Migration Version: V69_1
-- Safe, additive schema for recruitment stages, recruiter assignments,
-- evaluation records, and assignment audit history.
-- =========================================================================

-- 1. Extend job_applications with recruiter assignment fields
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS assigned_recruiter_id BIGINT;
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS assigned_by_user_id BIGINT;

CREATE INDEX IF NOT EXISTS idx_job_applications_assigned_recruiter ON job_applications (assigned_recruiter_id);

-- 2. Create recruitment_stages table (support company-configurable and platform default stages)
CREATE TABLE IF NOT EXISTS recruitment_stages (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    job_id BIGINT,
    stage_code VARCHAR(50) NOT NULL,
    stage_name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    display_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_terminal BOOLEAN NOT NULL DEFAULT FALSE,
    color_code VARCHAR(20) DEFAULT '#4F46E5',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_recruitment_stages_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_recruitment_stages_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_recruitment_stages_company ON recruitment_stages (company_id, is_active);
CREATE INDEX IF NOT EXISTS idx_recruitment_stages_job ON recruitment_stages (job_id, is_active);
CREATE INDEX IF NOT EXISTS idx_recruitment_stages_code ON recruitment_stages (stage_code);

-- Seed platform default stages (company_id IS NULL)
INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'APPLIED', 'Applied', 'Candidate applied for job', 1, TRUE, FALSE, '#6366F1'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'APPLIED');

INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'SCREENING', 'Screening', 'Resume and questionnaire screening', 2, TRUE, FALSE, '#0EA5E9'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'SCREENING');

INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'SHORTLISTED', 'Shortlisted', 'Shortlisted for interview rounds', 3, TRUE, FALSE, '#8B5CF6'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'SHORTLISTED');

INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'INTERVIEW', 'Interview', 'Technical and behavioral interview rounds', 4, TRUE, FALSE, '#F59E0B'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'INTERVIEW');

INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'OFFER', 'Offer', 'Compensation proposal and formal offer extended', 5, TRUE, FALSE, '#10B981'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'OFFER');

INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'HIRED', 'Hired', 'Offer accepted and candidate onboarded', 6, TRUE, TRUE, '#059669'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'HIRED');

INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'REJECTED', 'Rejected', 'Application not selected for position', 7, TRUE, TRUE, '#EF4444'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'REJECTED');

INSERT INTO recruitment_stages (company_id, job_id, stage_code, stage_name, description, display_order, is_active, is_terminal, color_code)
SELECT NULL, NULL, 'WITHDRAWN', 'Withdrawn', 'Candidate withdrew application', 8, TRUE, TRUE, '#6B7280'
WHERE NOT EXISTS (SELECT 1 FROM recruitment_stages WHERE company_id IS NULL AND stage_code = 'WITHDRAWN');

-- 3. Create candidate_evaluations table (confidential recruiter evaluation records)
CREATE TABLE IF NOT EXISTS candidate_evaluations (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    reviewer_name VARCHAR(150),
    reviewer_email VARCHAR(150),
    stage VARCHAR(50) NOT NULL,
    rating INT CHECK (rating IS NULL OR (rating >= 1 AND rating <= 5)),
    recommendation VARCHAR(50),
    summary_notes TEXT,
    technical_score INT CHECK (technical_score IS NULL OR (technical_score >= 0 AND technical_score <= 100)),
    cultural_score INT CHECK (cultural_score IS NULL OR (cultural_score >= 0 AND cultural_score <= 100)),
    strengths TEXT,
    weaknesses TEXT,
    is_confidential BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidate_eval_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_candidate_eval_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_candidate_evaluations_app ON candidate_evaluations (application_id);
CREATE INDEX IF NOT EXISTS idx_candidate_evaluations_reviewer ON candidate_evaluations (reviewer_id);

-- 4. Create application_assignment_history table (recruiter assignment audit trail)
CREATE TABLE IF NOT EXISTS application_assignment_history (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    assigned_recruiter_id BIGINT,
    previous_recruiter_id BIGINT,
    assigned_by_user_id BIGINT NOT NULL,
    assigned_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes VARCHAR(1000),
    CONSTRAINT fk_app_assign_hist_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_app_assign_hist_recruiter FOREIGN KEY (assigned_recruiter_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_app_assign_hist_actor FOREIGN KEY (assigned_by_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_assignment_hist_app ON application_assignment_history (application_id);
CREATE INDEX IF NOT EXISTS idx_app_assignment_hist_recruiter ON application_assignment_history (assigned_recruiter_id);
