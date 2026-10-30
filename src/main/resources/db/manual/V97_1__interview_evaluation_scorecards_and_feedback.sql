-- ==============================================================================
-- MODULE 23: INTERVIEW EVALUATION, SCORECARDS & STRUCTURED FEEDBACK ENGINE
-- Version: V97_1
-- Non-destructive PostgreSQL migration script
-- ==============================================================================

CREATE TABLE IF NOT EXISTS scorecards (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    round_type VARCHAR(50) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_scorecard_company_title_version UNIQUE (company_id, title, version)
);

CREATE INDEX IF NOT EXISTS idx_scorecards_company_id ON scorecards(company_id);
CREATE INDEX IF NOT EXISTS idx_scorecards_round_type ON scorecards(round_type);
CREATE INDEX IF NOT EXISTS idx_scorecards_status ON scorecards(status);

CREATE TABLE IF NOT EXISTS scorecard_criteria (
    id BIGSERIAL PRIMARY KEY,
    scorecard_id BIGINT NOT NULL REFERENCES scorecards(id) ON DELETE CASCADE,
    category VARCHAR(50) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    rating_scale_min INT NOT NULL DEFAULT 1,
    rating_scale_max INT NOT NULL DEFAULT 5,
    evaluation_guidance TEXT,
    is_required BOOLEAN NOT NULL DEFAULT TRUE,
    requires_written_evidence BOOLEAN NOT NULL DEFAULT FALSE,
    min_evidence_length INT NOT NULL DEFAULT 0,
    sequence_order INT NOT NULL DEFAULT 0,
    weight NUMERIC(3, 2) NOT NULL DEFAULT 1.00,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_scorecard_criteria_scorecard_id ON scorecard_criteria(scorecard_id);
CREATE INDEX IF NOT EXISTS idx_scorecard_criteria_order ON scorecard_criteria(scorecard_id, sequence_order);

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS scorecard_id BIGINT;
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS scorecard_version INT DEFAULT 1;
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS status VARCHAR(30) DEFAULT 'SUBMITTED';
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS is_locked BOOLEAN DEFAULT TRUE;
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS strengths VARCHAR(2000);
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS weaknesses_or_concerns VARCHAR(2000);
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS criterion_responses_json TEXT;
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS reopened_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS reopened_by_user_id BIGINT;
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS reopen_reason VARCHAR(1000);
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 1;

CREATE INDEX IF NOT EXISTS idx_interview_evaluations_status ON interview_evaluations(status);

CREATE TABLE IF NOT EXISTS interview_evaluation_history (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id BIGINT NOT NULL REFERENCES interview_evaluations(id) ON DELETE CASCADE,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    version INT NOT NULL,
    technical_score INT,
    communication_score INT,
    problem_solving_score INT,
    system_design_score INT,
    overall_score NUMERIC(3, 1),
    recommendation VARCHAR(30),
    feedback VARCHAR(2000),
    criterion_responses_json TEXT,
    strengths VARCHAR(2000),
    weaknesses_or_concerns VARCHAR(2000),
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    superseded_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    superseded_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reopen_reason VARCHAR(1000)
);

CREATE INDEX IF NOT EXISTS idx_eval_history_eval_id ON interview_evaluation_history(evaluation_id);
CREATE INDEX IF NOT EXISTS idx_eval_history_interview_id ON interview_evaluation_history(interview_id);

