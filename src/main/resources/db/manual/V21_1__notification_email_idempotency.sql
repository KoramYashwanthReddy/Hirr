-- Module 21 compatibility migration for installations that were created
-- before the idempotency and retry columns were added to schema.sql.
-- Run manually using the procedure in docs/module-21-database-migration.md.
-- This script intentionally aborts rather than deleting or rewriting history.

BEGIN;

ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(255);

ALTER TABLE email_messages
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(255),
    ADD COLUMN IF NOT EXISTS next_attempt_at TIMESTAMP WITHOUT TIME ZONE;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM notifications
        WHERE idempotency_key IS NOT NULL
        GROUP BY idempotency_key
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Module 21 migration stopped: duplicate non-null notifications.idempotency_key values exist';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM email_messages
        WHERE idempotency_key IS NOT NULL
        GROUP BY idempotency_key
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Module 21 migration stopped: duplicate non-null email_messages.idempotency_key values exist';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_notifications_idempotency
    ON notifications (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_email_messages_idempotency
    ON email_messages (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

COMMIT;
