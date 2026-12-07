-- A refund is a financial command. One idempotency key can create at most one
-- refund reservation, including when retries race across application instances.
CREATE UNIQUE INDEX IF NOT EXISTS uk_refund_idempotency
    ON billing_refunds (idempotency_key)
    WHERE idempotency_key IS NOT NULL;
