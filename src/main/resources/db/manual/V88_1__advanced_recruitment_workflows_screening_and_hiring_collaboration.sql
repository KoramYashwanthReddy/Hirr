-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V88.1
-- DOMAIN: RECRUITMENT_WORKFLOWS
-- DESCRIPTION: Module 39 - Advanced Recruitment Workflows, Screening & Hiring Collaboration
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

-- 1. Job-specific Screening Criteria and Scorecards
CREATE TABLE IF NOT EXISTS job_screening_criteria (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    version INT NOT NULL DEFAULT 1,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    minimum_passing_score NUMERIC(5, 2) DEFAULT 70.0,
    is_weighted BOOLEAN DEFAULT TRUE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_screening_criteria_job_version UNIQUE (job_id, version)
);

CREATE INDEX IF NOT EXISTS idx_jsc_job_id ON job_screening_criteria(job_id);
CREATE INDEX IF NOT EXISTS idx_jsc_company_id ON job_screening_criteria(company_id);
CREATE INDEX IF NOT EXISTS idx_jsc_job_active ON job_screening_criteria(job_id, is_active);

-- 2. Screening Criterion Items (Rubric & Weights)
CREATE TABLE IF NOT EXISTS job_screening_criterion_items (
    id BIGSERIAL PRIMARY KEY,
    criteria_id BIGINT NOT NULL REFERENCES job_screening_criteria(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    category VARCHAR(50) NOT NULL,
    description VARCHAR(1000),
    evaluation_instructions VARCHAR(2000),
    is_required BOOLEAN DEFAULT FALSE,
    weight INT DEFAULT 20,
    min_score INT DEFAULT 1,
    max_score INT DEFAULT 5,
    rule_type VARCHAR(50) DEFAULT 'RATING_SCALE',
    display_order INT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_jsci_criteria_id ON job_screening_criterion_items(criteria_id);

-- 3. Application Screening Assessments
CREATE TABLE IF NOT EXISTS application_screening_assessments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    reviewer_id BIGINT NOT NULL REFERENCES users(id),
    reviewer_name VARCHAR(150),
    reviewer_email VARCHAR(150),
    criteria_version INT NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL DEFAULT 'NOT_STARTED',
    total_score NUMERIC(5, 2),
    passed_criteria_count INT DEFAULT 0,
    failed_criteria_count INT DEFAULT 0,
    is_qualified BOOLEAN DEFAULT FALSE,
    recommendation VARCHAR(50),
    summary_notes TEXT,
    is_second_review_requested BOOLEAN DEFAULT FALSE,
    second_reviewer_id BIGINT REFERENCES users(id),
    submitted_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_asa_app_id ON application_screening_assessments(application_id);
CREATE INDEX IF NOT EXISTS idx_asa_job_id ON application_screening_assessments(job_id);
CREATE INDEX IF NOT EXISTS idx_asa_company_id ON application_screening_assessments(company_id);
CREATE INDEX IF NOT EXISTS idx_asa_reviewer_id ON application_screening_assessments(reviewer_id);
CREATE INDEX IF NOT EXISTS idx_asa_status ON application_screening_assessments(status);

-- 4. Criterion-level Assessment Responses
CREATE TABLE IF NOT EXISTS application_screening_item_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES application_screening_assessments(id) ON DELETE CASCADE,
    criterion_item_id BIGINT REFERENCES job_screening_criterion_items(id) ON DELETE SET NULL,
    criterion_name VARCHAR(200) NOT NULL,
    category VARCHAR(50),
    score INT,
    passed BOOLEAN DEFAULT TRUE,
    notes VARCHAR(2000)
);

CREATE INDEX IF NOT EXISTS idx_asia_assessment_id ON application_screening_item_assessments(assessment_id);

-- 5. Collaborative Hiring Decisions, Approvals & Overrides
CREATE TABLE IF NOT EXISTS hiring_decisions (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    decision_maker_id BIGINT NOT NULL REFERENCES users(id),
    decision_maker_name VARCHAR(150),
    decision VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    recommendation VARCHAR(50),
    rationale VARCHAR(2000),
    notes TEXT,
    requires_approval BOOLEAN DEFAULT FALSE,
    approval_status VARCHAR(50) DEFAULT 'NOT_REQUIRED',
    approver_id BIGINT REFERENCES users(id),
    approver_name VARCHAR(150),
    approval_notes VARCHAR(1000),
    approved_at TIMESTAMP,
    is_override BOOLEAN DEFAULT FALSE,
    override_reason VARCHAR(1000),
    original_decision VARCHAR(50),
    override_actor_id BIGINT REFERENCES users(id),
    decided_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_hd_app_id ON hiring_decisions(application_id);
CREATE INDEX IF NOT EXISTS idx_hd_job_id ON hiring_decisions(job_id);
CREATE INDEX IF NOT EXISTS idx_hd_company_id ON hiring_decisions(company_id);
CREATE INDEX IF NOT EXISTS idx_hd_decision ON hiring_decisions(decision);
CREATE INDEX IF NOT EXISTS idx_hd_approval_status ON hiring_decisions(approval_status);

-- 6. Reviewer Assignments & Recruitment SLA Tracking
CREATE TABLE IF NOT EXISTS recruitment_task_assignments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    assignee_id BIGINT NOT NULL REFERENCES users(id),
    assignee_name VARCHAR(150),
    assignee_role VARCHAR(50) NOT NULL,
    task_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    due_at TIMESTAMP,
    completed_at TIMESTAMP,
    assigned_by_user_id BIGINT REFERENCES users(id),
    notes VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rta_app_id ON recruitment_task_assignments(application_id);
CREATE INDEX IF NOT EXISTS idx_rta_assignee_id ON recruitment_task_assignments(assignee_id);
CREATE INDEX IF NOT EXISTS idx_rta_company_id ON recruitment_task_assignments(company_id);
CREATE INDEX IF NOT EXISTS idx_rta_status ON recruitment_task_assignments(status);
CREATE INDEX IF NOT EXISTS idx_rta_due_at ON recruitment_task_assignments(due_at);
