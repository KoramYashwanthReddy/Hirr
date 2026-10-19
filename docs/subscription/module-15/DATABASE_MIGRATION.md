# DATABASE MIGRATION SPECIFICATION

---

## 1. Schema Definition (`src/main/resources/schema.sql`)

Section 55 defines the durable table `billing_idempotency_records`:

```sql
-- 55. Billing Idempotency Records Table (Module 15: Idempotent Payment Processing)
CREATE TABLE IF NOT EXISTS billing_idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    scope VARCHAR(128) NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    billing_account_id BIGINT,
    request_fingerprint VARCHAR(128) NOT NULL,
    status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
    response_code INT,
    response_payload TEXT,
    resource_id VARCHAR(128),
    retry_count INT NOT NULL DEFAULT 0,
    error_message TEXT,
    error_category VARCHAR(64),
    lease_expires_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_billing_idempotency_scope_key UNIQUE (scope, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_billing_idempotency_status_expires 
    ON billing_idempotency_records (status, lease_expires_at);

CREATE INDEX IF NOT EXISTS idx_billing_idempotency_resource 
    ON billing_idempotency_records (resource_id);

CREATE INDEX IF NOT EXISTS idx_billing_idempotency_account 
    ON billing_idempotency_records (billing_account_id);
```

---

## 2. Integrity & Performance Invariants

- **Unique Constraint (`uq_billing_idempotency_scope_key`)**: Guarantees zero duplicate records for a given idempotency key inside any tenant scope.
- **Index `idx_billing_idempotency_status_expires`**: Optimized for periodic background sweeping of expired worker leases and dead-letter sweeps.
- **Index `idx_billing_idempotency_resource`**: Fast lookups by associated business entities (e.g. `order_id`, `sub_id`, `txn_id`).
- **Optimistic Locking (`version`)**: Prevents race conditions during concurrent updates.
