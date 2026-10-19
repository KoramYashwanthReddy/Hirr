-- ============================================================================
-- V48_1__recommendation_activities_and_impression_tracking.sql
-- HirrApp Recommendation Engine — Module 07: User Activity, Interaction & Impression Tracking
-- ============================================================================

-- 1. Extend recommendation_impressions with ranking position, dwell time, and idempotency key
ALTER TABLE recommendation_impressions
    ADD COLUMN IF NOT EXISTS position INT,
    ADD COLUMN IF NOT EXISTS dwell_time_ms BIGINT,
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(150);

CREATE INDEX IF NOT EXISTS idx_rec_impressions_idempotency
    ON recommendation_impressions (user_id, idempotency_key);

-- 2. Create recommendation_activities table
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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_activities_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_rec_act_user_created ON recommendation_activities (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_act_user_cat_type ON recommendation_activities (user_id, category, activity_type);
CREATE INDEX IF NOT EXISTS idx_rec_act_user_target ON recommendation_activities (user_id, category, target_id);
CREATE INDEX IF NOT EXISTS idx_rec_act_tracking ON recommendation_activities (tracking_id);
CREATE INDEX IF NOT EXISTS idx_rec_act_idempotency ON recommendation_activities (user_id, idempotency_key);
