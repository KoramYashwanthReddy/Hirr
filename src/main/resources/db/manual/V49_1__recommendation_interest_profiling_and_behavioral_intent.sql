-- ============================================================================
-- V49_1__recommendation_interest_profiling_and_behavioral_intent.sql
-- HirrApp Recommendation Engine — Module 08: User Interest Profiling & Behavioral Intent Modeling
-- ============================================================================

-- 1. Create user_interest_profiles table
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
    top_locations VARCHAR(1000),
    top_categories VARCHAR(1000),
    dimensions_json TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    profile_version BIGINT NOT NULL DEFAULT 1,
    last_calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_int_prof_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_user_int_prof_user ON user_interest_profiles (user_id);
CREATE INDEX IF NOT EXISTS idx_user_int_prof_intent ON user_interest_profiles (primary_intent);
CREATE INDEX IF NOT EXISTS idx_user_int_prof_calc ON user_interest_profiles (last_calculated_at DESC);

-- 2. Create user_interest_dimensions table
CREATE TABLE IF NOT EXISTS user_interest_dimensions (
    id BIGSERIAL PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    dimension VARCHAR(50) NOT NULL,
    dimension_key VARCHAR(100) NOT NULL,
    score INT NOT NULL DEFAULT 0,
    evidence_count INT NOT NULL DEFAULT 1,
    last_interaction_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_int_dim_profile FOREIGN KEY (profile_id) REFERENCES user_interest_profiles(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_int_dim_profile_key UNIQUE (profile_id, dimension, dimension_key)
);

CREATE INDEX IF NOT EXISTS idx_user_int_dim_profile ON user_interest_dimensions (profile_id);
CREATE INDEX IF NOT EXISTS idx_user_int_dim_lookup ON user_interest_dimensions (profile_id, dimension);
CREATE INDEX IF NOT EXISTS idx_user_int_dim_score ON user_interest_dimensions (dimension, score DESC);
