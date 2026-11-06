-- ============================================================
-- MODULE 18: RESUME INTELLIGENCE JOB MATCHING & EXPLAINABLE SCORING
-- Version: V161_1
-- ============================================================

-- 1. Extend candidate_job_matches with explainability and data-completeness metadata
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS scoring_rule_version VARCHAR(32) DEFAULT 'v18.1.0';
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS data_completeness VARCHAR(32) DEFAULT 'COMPLETE';
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS is_provisional BOOLEAN DEFAULT FALSE;
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS explanation_json TEXT;
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS requirements_breakdown_json TEXT;

-- 2. Indexes for efficient lookup and freshness querying
CREATE INDEX IF NOT EXISTS idx_cjm_completeness ON candidate_job_matches (data_completeness);
CREATE INDEX IF NOT EXISTS idx_cjm_cand_job_updated ON candidate_job_matches (candidate_id, job_id, updated_at DESC);

