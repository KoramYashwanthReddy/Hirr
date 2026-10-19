-- Module 38: Recommendation Engine Performance, Scalability & Resilience
-- Idempotent composite indexes for query optimization, high-throughput matching, and background scheduling

CREATE INDEX IF NOT EXISTS idx_job_postings_status_deadline ON job_postings (status, application_deadline);
CREATE INDEX IF NOT EXISTS idx_cjm_cand_job_score ON candidate_job_matches (candidate_id, job_id, compatibility_score DESC);
CREATE INDEX IF NOT EXISTS idx_user_skills_user_skill_level ON user_skills (user_id, skill_id, proficiency_level);
CREATE INDEX IF NOT EXISTS idx_rec_task_polling ON recommendation_background_tasks (status, scheduled_at, priority);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_target_cat ON recommendation_feedback (user_id, target_id, category);
CREATE INDEX IF NOT EXISTS idx_interviews_status_scheduled ON interviews (status, scheduled_at);
