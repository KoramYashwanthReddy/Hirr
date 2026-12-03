ALTER TABLE auth_refresh_tokens
    ADD COLUMN IF NOT EXISTS session_id VARCHAR(36);

UPDATE auth_refresh_tokens
SET session_id = gen_random_uuid()::text
WHERE session_id IS NULL;

ALTER TABLE auth_refresh_tokens
    ALTER COLUMN session_id SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_auth_refresh_tokens_user_session
    ON auth_refresh_tokens(user_id, session_id);
