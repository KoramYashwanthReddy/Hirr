-- Expand users with typed, authoritative authentication-abuse state. No table added.
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS failed_auth_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS locked_until TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS last_authenticated_at TIMESTAMP WITHOUT TIME ZONE;

-- V1_52 moved these IAM fields into users.security_profile JSONB. Copy valid legacy values
-- into typed columns while retaining the original JSON document for forward repair/audit.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'users' AND column_name = 'security_profile'
    ) THEN
        EXECUTE $backfill$
            UPDATE users
            SET failed_auth_count = CASE
                    WHEN security_profile ->> 'failed_login_count' ~ '^[0-9]{1,10}$' THEN
                        CASE WHEN (security_profile ->> 'failed_login_count')::BIGINT <= 2147483647
                             THEN (security_profile ->> 'failed_login_count')::INTEGER
                             ELSE failed_auth_count END
                    ELSE failed_auth_count
                END,
                locked_until = CASE
                    WHEN security_profile ->> 'locked_until' ~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}T.*(Z|[+-][0-9]{2}:[0-9]{2})$'
                    THEN ((security_profile ->> 'locked_until')::TIMESTAMPTZ AT TIME ZONE 'UTC')
                    ELSE locked_until
                END
            WHERE security_profile IS NOT NULL
        $backfill$;
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_users_failed_auth_count_nonnegative'
          AND conrelid = 'users'::regclass
    ) THEN
        ALTER TABLE users ADD CONSTRAINT chk_users_failed_auth_count_nonnegative
            CHECK (failed_auth_count >= 0);
    END IF;
END $$;
