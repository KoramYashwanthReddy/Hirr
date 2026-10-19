-- ============================================================================
-- V45_1__recommendation_persistence_and_feedback.sql
-- HirrApp Recommendation Engine — Module 03: Data Persistence, Schema & Repositories
-- ============================================================================

-- 1. JOB POSTINGS TABLE (Formalizing DDL for existing JobPosting entity)
CREATE TABLE IF NOT EXISTS job_postings (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    title VARCHAR(255) NOT NULL,
    subtitle VARCHAR(255),
    company VARCHAR(255) NOT NULL,
    company_domain VARCHAR(255),
    location VARCHAR(255),
    employment_type VARCHAR(100),
    department VARCHAR(100),
    experience_level VARCHAR(100),
    application_deadline VARCHAR(100),
    notification_email VARCHAR(255),
    require_resume BOOLEAN DEFAULT TRUE,
    auto_reply BOOLEAN DEFAULT TRUE,
    status VARCHAR(50) DEFAULT 'ACTIVE',
    applications_count INT DEFAULT 0,
    description VARCHAR(2000),
    salary_range VARCHAR(255),
    responsibilities VARCHAR(2000),
    posted_by VARCHAR(255),
    openings_count INT DEFAULT 2,
    contact_email VARCHAR(255),
    skills VARCHAR(1000),
    views_count INT DEFAULT 0,
    saved_count INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_job_postings_company_id ON job_postings (company_id);
CREATE INDEX IF NOT EXISTS idx_job_postings_status ON job_postings (status);
CREATE INDEX IF NOT EXISTS idx_job_postings_location ON job_postings (location);
CREATE INDEX IF NOT EXISTS idx_job_postings_created_at ON job_postings (created_at DESC);

-- 2. USER JOB PREFERENCES SCHEMA ALIGNMENT
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS notice_period VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS expected_salary VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS start_date VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS visibility VARCHAR(50) DEFAULT 'everyone';

-- 3. USER SAVED JOBS TABLE
CREATE TABLE IF NOT EXISTS user_saved_jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_saved_jobs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_saved_jobs_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_saved_jobs UNIQUE (user_id, job_id)
);

CREATE INDEX IF NOT EXISTS idx_saved_jobs_user_created ON user_saved_jobs (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_saved_jobs_job_id ON user_saved_jobs (job_id);

-- 4. RECOMMENDATION FEEDBACK TABLE (User-level active interaction & feedback state)
CREATE TABLE IF NOT EXISTS recommendation_feedback (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    feedback_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    tracking_id VARCHAR(100),
    company_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_feedback_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_rec_feedback_user_cat_target UNIQUE (user_id, category, target_id)
);

CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_created ON recommendation_feedback (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_target_cat ON recommendation_feedback (category, target_id, feedback_type);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_type ON recommendation_feedback (user_id, feedback_type);

-- 5. RECOMMENDATION IMPRESSIONS TABLE (Append-only delivery and render events)
CREATE TABLE IF NOT EXISTS recommendation_impressions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    tracking_id VARCHAR(100),
    source_placement VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_impressions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_rec_impressions_user_created ON recommendation_impressions (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_impressions_user_cat_target ON recommendation_impressions (user_id, category, target_id);
CREATE INDEX IF NOT EXISTS idx_rec_impressions_tracking ON recommendation_impressions (tracking_id);
