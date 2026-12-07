-- A checkout is a financial command. A billing account can use an
-- idempotency key only once, even if application instances race to create it.
-- Legacy NULL keys remain permitted and are not considered equal.
CREATE UNIQUE INDEX IF NOT EXISTS uk_chk_account_idempotency
    ON billing_checkout_sessions (billing_account_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
