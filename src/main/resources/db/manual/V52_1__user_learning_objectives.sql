-- ====================================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 15: SKILL GAP & LEARNING RECOMMENDATIONS
-- Migration V52_1: User Learning Objectives Table
-- ====================================================================================

CREATE TABLE IF NOT EXISTS user_learning_objectives (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    skill_id BIGINT REFERENCES skills(id) ON DELETE SET NULL,
    skill_name VARCHAR(100) NOT NULL,
    target_role VARCHAR(150),
    status VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    priority VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    notes TEXT,
    target_completion_date TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_user_learning_obj_user_skill_role UNIQUE (user_id, skill_name, target_role)
);

CREATE INDEX IF NOT EXISTS idx_user_learning_obj_user_status ON user_learning_objectives (user_id, status);
CREATE INDEX IF NOT EXISTS idx_user_learning_obj_skill ON user_learning_objectives (skill_name);
