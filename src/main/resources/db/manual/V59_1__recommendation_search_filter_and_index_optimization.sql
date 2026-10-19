-- Module 30: Recommendation Search, Filtering, Sorting & Pagination Optimization
-- Idempotent DDL script for PostgreSQL 18.4

CREATE INDEX IF NOT EXISTS idx_job_postings_status_created ON job_postings (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_job_postings_status_loc ON job_postings (status, location);
CREATE INDEX IF NOT EXISTS idx_job_postings_status_emp ON job_postings (status, employment_type);
CREATE INDEX IF NOT EXISTS idx_job_postings_comp_status ON job_postings (company_id, status);

CREATE INDEX IF NOT EXISTS idx_cjm_job_score ON candidate_job_matches (job_id, compatibility_score DESC);
CREATE INDEX IF NOT EXISTS idx_cjm_cand_score ON candidate_job_matches (candidate_id, compatibility_score DESC);

CREATE INDEX IF NOT EXISTS idx_rec_fb_user_cat_type ON user_recommendation_feedbacks (user_id, category, feedback_type);
CREATE INDEX IF NOT EXISTS idx_rec_pers_user_type_score ON recommendation_persistence (user_id, recommendation_type, score DESC);
