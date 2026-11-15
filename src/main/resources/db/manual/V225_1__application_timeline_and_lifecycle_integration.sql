-- Module 39: Application Submission, Lifecycle State & Candidate Application Timeline Integration
-- Indexes for application-scoped, chronologically ordered timeline retrieval and audit verification

CREATE INDEX IF NOT EXISTS idx_status_history_app_changed 
ON application_status_history(application_id, changed_at ASC);

CREATE INDEX IF NOT EXISTS idx_job_app_user_created 
ON job_applications(user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_job_app_job_created 
ON job_applications(job_id, created_at DESC);

