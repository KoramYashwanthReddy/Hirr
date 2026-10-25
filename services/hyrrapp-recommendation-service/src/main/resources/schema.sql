-- =============================================================================
-- HIRRAPP RECOMMENDATION SERVICE SCHEMA (Module 37)
-- Database: hyrrapp_recommendation_db
-- Strict Boundary: Recommendation Domain Only, Zero Cross-Service Foreign Keys
-- PostgreSQL Safety Invariant: Never connect to default postgres port!
-- =============================================================================

-- 1. CANDIDATE JOB MATCHES
CREATE TABLE IF NOT EXISTS candidate_job_matches (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    compatibility_score NUMERIC(5, 2) NOT NULL,
    compatibility_level VARCHAR(50) NOT NULL,
    required_skills_coverage NUMERIC(5, 2),
    preferred_skills_coverage NUMERIC(5, 2),
    matched_skills_count INT NOT NULL DEFAULT 0,
    missing_skills_count INT NOT NULL DEFAULT 0,
    explanation TEXT,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_cjm_candidate_job UNIQUE (candidate_id, job_id)
);

CREATE INDEX IF NOT EXISTS idx_cjm_job_score ON candidate_job_matches (job_id, compatibility_score DESC);
CREATE INDEX IF NOT EXISTS idx_cjm_cand_score ON candidate_job_matches (candidate_id, compatibility_score DESC);
CREATE INDEX IF NOT EXISTS idx_cjm_updated_at ON candidate_job_matches (updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_cjm_cand_job_score ON candidate_job_matches (candidate_id, job_id, compatibility_score DESC);

-- 2. USER SAVED JOBS (BOOKMARKS)
CREATE TABLE IF NOT EXISTS user_saved_jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_saved_jobs UNIQUE (user_id, job_id)
);

CREATE INDEX IF NOT EXISTS idx_saved_jobs_user_created ON user_saved_jobs (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_saved_jobs_job_id ON user_saved_jobs (job_id);

-- 3. USER RECOMMENDATION PREFERENCES
CREATE TABLE IF NOT EXISTS user_recommendation_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    discovery_pace VARCHAR(20) NOT NULL DEFAULT 'BALANCED',
    include_remote_outside_country BOOLEAN NOT NULL DEFAULT FALSE,
    notify_on_high_confidence_match BOOLEAN NOT NULL DEFAULT TRUE,
    min_match_score_threshold INT NOT NULL DEFAULT 70,
    preferred_job_types VARCHAR(500),
    preferred_locations VARCHAR(500),
    excluded_categories VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_rec_pref_user_id ON user_recommendation_preferences (user_id);

-- 4. RECOMMENDATION FEEDBACK
CREATE TABLE IF NOT EXISTS recommendation_feedback (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    feedback_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    tracking_id VARCHAR(100),
    company_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    dismissed_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_rec_feedback_user_cat_target UNIQUE (user_id, category, target_id)
);

CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_created ON recommendation_feedback (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_target_cat ON recommendation_feedback (category, target_id, feedback_type);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_type ON recommendation_feedback (user_id, feedback_type);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_cat_active ON recommendation_feedback (user_id, category, is_active);

-- 5. RECOMMENDATION IMPRESSIONS
CREATE TABLE IF NOT EXISTS recommendation_impressions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    tracking_id VARCHAR(100),
    position INT,
    dwell_time_ms BIGINT,
    idempotency_key VARCHAR(150),
    source_placement VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_impressions_user_created ON recommendation_impressions (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_impressions_user_cat_target ON recommendation_impressions (user_id, category, target_id);
CREATE INDEX IF NOT EXISTS idx_rec_impressions_tracking ON recommendation_impressions (tracking_id);
CREATE INDEX IF NOT EXISTS idx_rec_impressions_idempotency ON recommendation_impressions (user_id, idempotency_key);

-- 6. RECOMMENDATION ACTIVITIES
CREATE TABLE IF NOT EXISTS recommendation_activities (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    activity_type VARCHAR(60) NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    tracking_id VARCHAR(100),
    position INT,
    dwell_time_ms BIGINT,
    source_placement VARCHAR(100),
    metadata VARCHAR(1000),
    idempotency_key VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_act_user_created ON recommendation_activities (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_act_user_cat_type ON recommendation_activities (user_id, category, activity_type);
CREATE INDEX IF NOT EXISTS idx_rec_act_user_target ON recommendation_activities (user_id, category, target_id);
CREATE INDEX IF NOT EXISTS idx_rec_act_tracking ON recommendation_activities (tracking_id);

-- 7. USER LEARNING OBJECTIVES
CREATE TABLE IF NOT EXISTS user_learning_objectives (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    skill_id BIGINT,
    skill_name VARCHAR(100) NOT NULL,
    target_role VARCHAR(150),
    status VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    priority VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    notes VARCHAR(2000),
    target_completion_date TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_learning_obj_user_skill_role UNIQUE (user_id, skill_name, target_role)
);

CREATE INDEX IF NOT EXISTS idx_user_learning_obj_user_status ON user_learning_objectives (user_id, status);
CREATE INDEX IF NOT EXISTS idx_user_learning_obj_skill ON user_learning_objectives (skill_name);

-- 8. USER INTEREST PROFILES
CREATE TABLE IF NOT EXISTS user_interest_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    primary_intent VARCHAR(50) NOT NULL,
    secondary_intent VARCHAR(50),
    intent_confidence INT NOT NULL DEFAULT 50,
    intent_explanation VARCHAR(500),
    top_skills VARCHAR(1000),
    top_job_titles VARCHAR(1000),
    top_industries VARCHAR(1000),
    last_calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_int_prof_user ON user_interest_profiles (user_id);
CREATE INDEX IF NOT EXISTS idx_user_int_prof_intent ON user_interest_profiles (primary_intent);

-- 9. USER INTEREST DIMENSIONS
CREATE TABLE IF NOT EXISTS user_interest_dimensions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    dimension VARCHAR(50) NOT NULL,
    affinity_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    confidence INT NOT NULL DEFAULT 50,
    interaction_count INT NOT NULL DEFAULT 0,
    last_signal_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_dimension UNIQUE (user_id, dimension)
);

CREATE INDEX IF NOT EXISTS idx_user_dim_user ON user_interest_dimensions (user_id);

-- 10. RECRUITER TASKS
CREATE TABLE IF NOT EXISTS recruiter_tasks (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    recruiter_id BIGINT NOT NULL,
    job_id BIGINT,
    application_id BIGINT,
    candidate_name VARCHAR(150),
    title VARCHAR(255) NOT NULL,
    priority VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'RECOMMENDED',
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL_HIRING_TASK',
    due_date DATE,
    notes VARCHAR(2000),
    action_url VARCHAR(500),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_comp_status ON recruiter_tasks (company_id, status);
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_rec_status ON recruiter_tasks (recruiter_id, status);
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_job ON recruiter_tasks (job_id);

-- 11. INBOX EVENTS (Transactional Consumer Deduplication)
CREATE TABLE IF NOT EXISTS inbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(150) NOT NULL UNIQUE,
    event_type VARCHAR(100) NOT NULL,
    consumer_name VARCHAR(100) NOT NULL,
    payload TEXT,
    processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'PROCESSED'
);

CREATE INDEX IF NOT EXISTS idx_inbox_events_id ON inbox_events (event_id);

-- =============================================================================
-- MODULE 38: CAREER INTELLIGENCE & RECOMMENDATION ANALYTICS TABLES
-- =============================================================================

-- 12. CANDIDATE SKILLS INVENTORY
CREATE TABLE IF NOT EXISTS candidate_skills (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    skill_name VARCHAR(100) NOT NULL,
    normalized_name VARCHAR(100) NOT NULL,
    category VARCHAR(50) NOT NULL DEFAULT 'TECHNICAL',
    proficiency_level VARCHAR(30) NOT NULL DEFAULT 'INTERMEDIATE',
    years_of_experience NUMERIC(4, 1) DEFAULT 1.0,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    verification_status VARCHAR(50) NOT NULL DEFAULT 'DECLARED',
    evidence_source VARCHAR(255),
    last_used_year INT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_cand_skill_norm UNIQUE (candidate_id, normalized_name)
);

CREATE INDEX IF NOT EXISTS idx_cand_skills_cand_id ON candidate_skills (candidate_id);
CREATE INDEX IF NOT EXISTS idx_cand_skills_normalized ON candidate_skills (normalized_name);
CREATE INDEX IF NOT EXISTS idx_cand_skills_cat ON candidate_skills (category);

-- 13. CAREER READINESS SNAPSHOTS
CREATE TABLE IF NOT EXISTS career_readiness_snapshots (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT,
    target_role VARCHAR(150),
    readiness_score NUMERIC(5, 2) NOT NULL,
    readiness_level VARCHAR(50) NOT NULL,
    required_skills_coverage NUMERIC(5, 2),
    preferred_skills_coverage NUMERIC(5, 2),
    matched_skills_count INT NOT NULL DEFAULT 0,
    missing_skills_count INT NOT NULL DEFAULT 0,
    partial_skills_count INT NOT NULL DEFAULT 0,
    algorithm_version VARCHAR(50) NOT NULL DEFAULT 'v2.1-deterministic',
    explanation TEXT,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_crs_cand_calculated ON career_readiness_snapshots (candidate_id, calculated_at DESC);
CREATE INDEX IF NOT EXISTS idx_crs_cand_job ON career_readiness_snapshots (candidate_id, job_id);

-- 14. SKILL MARKET TRENDS
CREATE TABLE IF NOT EXISTS skill_market_trends (
    id BIGSERIAL PRIMARY KEY,
    skill_name VARCHAR(100) NOT NULL UNIQUE,
    normalized_name VARCHAR(100) NOT NULL UNIQUE,
    category VARCHAR(50) NOT NULL DEFAULT 'TECHNICAL',
    demand_score INT NOT NULL DEFAULT 50,
    job_postings_count INT NOT NULL DEFAULT 0,
    growth_rate_percentage NUMERIC(5, 2) DEFAULT 0.0,
    demand_level VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    co_occurring_skills VARCHAR(1000),
    last_updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_smt_demand_score ON skill_market_trends (demand_score DESC);
CREATE INDEX IF NOT EXISTS idx_smt_normalized ON skill_market_trends (normalized_name);

-- 15. RECOMMENDATION METRIC AGGREGATES
CREATE TABLE IF NOT EXISTS recommendation_metric_aggregates (
    id BIGSERIAL PRIMARY KEY,
    algorithm_version VARCHAR(50) NOT NULL,
    reporting_window VARCHAR(30) NOT NULL,
    total_generated BIGINT NOT NULL DEFAULT 0,
    total_delivered BIGINT NOT NULL DEFAULT 0,
    unique_viewed BIGINT NOT NULL DEFAULT 0,
    saved_count BIGINT NOT NULL DEFAULT 0,
    apply_starts BIGINT NOT NULL DEFAULT 0,
    applications_submitted BIGINT NOT NULL DEFAULT 0,
    delivery_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0,
    view_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0,
    save_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0,
    application_conversion_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_rec_metric_ver_window UNIQUE (algorithm_version, reporting_window)
);

CREATE INDEX IF NOT EXISTS idx_rma_window ON recommendation_metric_aggregates (reporting_window, algorithm_version);
