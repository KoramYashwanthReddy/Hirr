-- ====================================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 10: RECOMMENDATION FEEDBACK & DISMISSALS
-- Migration V51_1: Backward-compatible enhancements to recommendation_feedback table
-- ====================================================================================

-- 1. Ensure recommendation_feedback table exists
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
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_feedback_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_rec_feedback_user_cat_target UNIQUE (user_id, category, target_id)
);

-- 2. Add is_active column if not present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'recommendation_feedback' AND column_name = 'is_active'
    ) THEN
        ALTER TABLE recommendation_feedback ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;
    END IF;
END $$;

-- 3. Add dismissed_at column if not present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'recommendation_feedback' AND column_name = 'dismissed_at'
    ) THEN
        ALTER TABLE recommendation_feedback ADD COLUMN dismissed_at TIMESTAMP WITHOUT TIME ZONE;
    END IF;
END $$;

-- 4. Add expires_at column if not present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'recommendation_feedback' AND column_name = 'expires_at'
    ) THEN
        ALTER TABLE recommendation_feedback ADD COLUMN expires_at TIMESTAMP WITHOUT TIME ZONE;
    END IF;
END $$;

-- 5. Performance indexes for active dismissals, lookups, and lifecycle
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_created ON recommendation_feedback (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_target_cat ON recommendation_feedback (category, target_id, feedback_type);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_type ON recommendation_feedback (user_id, feedback_type);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_cat_active ON recommendation_feedback (user_id, category, is_active);
CREATE INDEX IF NOT EXISTS idx_rec_feedback_expires ON recommendation_feedback (expires_at);
