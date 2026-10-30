-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V114.1
-- DOMAIN: CANDIDATE_CAREER_PASSPORT
-- DESCRIPTION: Module 50 - Candidate-Controlled Career Passport & Reusable Application Kit
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

-- 1. Candidate Reusable Cover Letters
CREATE TABLE IF NOT EXISTS candidate_cover_letters (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    content TEXT NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidate_cover_letters_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_candidate_cover_letters_user
    ON candidate_cover_letters(user_id, created_at DESC);

-- 2. Candidate Reusable Application Answers
CREATE TABLE IF NOT EXISTS candidate_reusable_answers (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    question_key VARCHAR(100) NOT NULL,
    question_label VARCHAR(255) NOT NULL,
    answer_text TEXT NOT NULL,
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidate_reusable_answers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_candidate_reusable_answer_user_key UNIQUE (user_id, question_key)
);

CREATE INDEX IF NOT EXISTS idx_candidate_reusable_answers_user
    ON candidate_reusable_answers(user_id);

-- 3. Enhance job_applications with explicit submitted cover letter content
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS cover_letter_content TEXT;

COMMENT ON TABLE candidate_cover_letters IS 'Candidate-controlled reusable cover letter drafts and templates';
COMMENT ON TABLE candidate_reusable_answers IS 'Candidate reusable answers for common recruitment application questions';
COMMENT ON COLUMN job_applications.cover_letter_content IS 'Snapshot of candidate cover letter content submitted with application';

