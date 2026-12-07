-- Refund request idempotency is transaction-scoped throughout the application.
-- Replace the earlier global key with a partial composite unique index without
-- rewriting the already-versioned V1_41 migration.
DROP INDEX IF EXISTS uk_refund_idempotency;
CREATE UNIQUE INDEX IF NOT EXISTS uk_refund_transaction_idempotency
    ON billing_refunds (transaction_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
