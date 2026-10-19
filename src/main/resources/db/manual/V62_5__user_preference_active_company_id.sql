-- V62_5: Add active_company_id to user_preferences table for persistent active company context
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS active_company_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_user_pref_active_company_id ON user_preferences(active_company_id);
