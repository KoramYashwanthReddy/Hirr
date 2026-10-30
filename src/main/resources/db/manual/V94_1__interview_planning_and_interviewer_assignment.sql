-- ==============================================================================
-- MODULE 20: INTERVIEW PLANNING, INTERVIEW ROUNDS & INTERVIEWER ASSIGNMENT
-- Migration: V94_1__interview_planning_and_interviewer_assignment.sql
-- ==============================================================================

-- 1. Alter interviews table to link plan and plan round
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS plan_id BIGINT;
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS plan_round_id BIGINT;

-- 2. Interview Plans table
CREATE TABLE IF NOT EXISTS interview_plans (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_interview_plans_company_id ON interview_plans(company_id);
CREATE INDEX IF NOT EXISTS idx_interview_plans_job_id ON interview_plans(job_id);
CREATE INDEX IF NOT EXISTS idx_interview_plans_status ON interview_plans(status);

-- 3. Interview Plan Rounds table
CREATE TABLE IF NOT EXISTS interview_plan_rounds (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES interview_plans(id) ON DELETE CASCADE,
    round_name VARCHAR(100) NOT NULL,
    round_type VARCHAR(30) NOT NULL,
    sequence_order INTEGER NOT NULL,
    expected_duration_minutes INTEGER NOT NULL DEFAULT 60,
    is_required BOOLEAN NOT NULL DEFAULT TRUE,
    objective VARCHAR(1000),
    evaluation_template_key VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_plan_rounds_plan_id ON interview_plan_rounds(plan_id);
CREATE INDEX IF NOT EXISTS idx_plan_rounds_order ON interview_plan_rounds(plan_id, sequence_order);

-- 4. Interview Assignments table
CREATE TABLE IF NOT EXISTS interview_assignments (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(30) NOT NULL DEFAULT 'PANEL_MEMBER',
    status VARCHAR(30) NOT NULL DEFAULT 'ASSIGNED',
    assigned_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    notes VARCHAR(1000),
    reassignment_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_interview_assignment UNIQUE (interview_id, interviewer_id)
);

CREATE INDEX IF NOT EXISTS idx_interview_assign_interview_id ON interview_assignments(interview_id);
CREATE INDEX IF NOT EXISTS idx_interview_assign_interviewer_id ON interview_assignments(interviewer_id);
CREATE INDEX IF NOT EXISTS idx_interview_assign_company_id ON interview_assignments(company_id);
CREATE INDEX IF NOT EXISTS idx_interviews_plan_id ON interviews(plan_id);
CREATE INDEX IF NOT EXISTS idx_interviews_plan_round_id ON interviews(plan_round_id);

