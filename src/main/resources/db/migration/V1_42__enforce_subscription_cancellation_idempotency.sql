ALTER TABLE billing_subscription_cancellations
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128);

DROP INDEX IF EXISTS uk_cancellation_idempotency;

CREATE UNIQUE INDEX IF NOT EXISTS uk_cancellation_subscription_idempotency
    ON billing_subscription_cancellations (subscription_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
