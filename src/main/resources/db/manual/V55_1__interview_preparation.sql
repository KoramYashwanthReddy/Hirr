-- ==============================================================================
-- V55_1__interview_preparation.sql
-- Module 20: Hiring Manager, Interview & Interview Preparation Recommendation Engine
-- ==============================================================================

CREATE TABLE IF NOT EXISTS interview_prep_checklists (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reviewed_candidate_profile BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_job_requirements BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_questions BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_rubric BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_prep_checklist_interview_interviewer UNIQUE (interview_id, interviewer_id)
);

CREATE INDEX IF NOT EXISTS idx_interview_prep_interview_id ON interview_prep_checklists(interview_id);
CREATE INDEX IF NOT EXISTS idx_interview_prep_interviewer_completed ON interview_prep_checklists(interviewer_id, completed);
