-- ====================================================================
-- HirrApp Recommendation Engine - Module 16
-- Migration: V53_1__candidate_job_matches.sql
-- Description: Candidate-to-Job Matching & Compatibility Scoring Persistence
-- ====================================================================

CREATE TABLE IF NOT EXISTS candidate_job_matches (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    compatibility_score NUMERIC(5, 2) NOT NULL,
    compatibility_level VARCHAR(50) NOT NULL,
    required_skills_coverage NUMERIC(5, 2) NULL,
    preferred_skills_coverage NUMERIC(5, 2) NULL,
    matched_skills_count INT NOT NULL DEFAULT 0,
    missing_skills_count INT NOT NULL DEFAULT 0,
    explanation TEXT NULL,
    calculated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_cjm_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cjm_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uk_cjm_candidate_job UNIQUE (candidate_id, job_id)
);

CREATE INDEX IF NOT EXISTS idx_cjm_candidate_score ON candidate_job_matches(candidate_id, compatibility_score DESC);
CREATE INDEX IF NOT EXISTS idx_cjm_job_score ON candidate_job_matches(job_id, compatibility_score DESC);
CREATE INDEX IF NOT EXISTS idx_cjm_updated_at ON candidate_job_matches(updated_at DESC);
