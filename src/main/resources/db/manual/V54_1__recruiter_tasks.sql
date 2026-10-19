-- ====================================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 19: RECRUITER PRODUCTIVITY & HIRING ACTIONS
-- Migration V54_1: Recruiter Tasks & Hiring Action Tracking
-- ====================================================================================

CREATE TABLE IF NOT EXISTS recruiter_tasks (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    recruiter_id BIGINT NOT NULL,
    job_id BIGINT,
    application_id BIGINT,
    candidate_name VARCHAR(150),
    title VARCHAR(255) NOT NULL,
    priority VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'RECOMMENDED',
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL_HIRING_TASK',
    due_date DATE,
    notes VARCHAR(2000),
    action_url VARCHAR(500),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_recruiter_tasks_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_recruiter_tasks_recruiter FOREIGN KEY (recruiter_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_company_status ON recruiter_tasks (company_id, status);
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_recruiter_status ON recruiter_tasks (recruiter_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_job_id ON recruiter_tasks (job_id);
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_app_id ON recruiter_tasks (application_id);
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_due_date ON recruiter_tasks (due_date);
