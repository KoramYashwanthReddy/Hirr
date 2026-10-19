-- ============================================================================
-- V47_1__recommendation_preferences_and_history.sql
-- HirrApp Recommendation Engine — Module 05: Recommendation Preferences & History Persistence
-- ============================================================================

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
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_rec_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_user_rec_pref_pace CHECK (discovery_pace IN ('EXPLORATORY', 'BALANCED', 'STRICT')),
    CONSTRAINT chk_user_rec_pref_min_score CHECK (min_match_score_threshold BETWEEN 50 AND 95)
);

CREATE INDEX IF NOT EXISTS idx_user_rec_pref_user ON user_recommendation_preferences (user_id);

CREATE TABLE IF NOT EXISTS recommendation_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    match_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    algorithm_version VARCHAR(50) NOT NULL DEFAULT 'v1.0-hybrid',
    tracking_id VARCHAR(100),
    company_id BIGINT,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_rec_history_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_rec_hist_user_created ON recommendation_history (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_hist_user_cat ON recommendation_history (user_id, category, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_hist_tracking ON recommendation_history (tracking_id);
CREATE INDEX IF NOT EXISTS idx_rec_hist_expires_at ON recommendation_history (expires_at);
