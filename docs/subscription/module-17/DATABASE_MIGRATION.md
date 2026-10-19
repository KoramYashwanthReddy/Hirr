# DATABASE MIGRATION

## Module 17 — HirrApp Subscription Platform

---

## 1. Schema Changes (Section 57 in `src/main/resources/schema.sql`)

### 1.1 Subscription Table Alterations
```sql
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS recurring_consent_status VARCHAR(32) DEFAULT 'AUTHORIZED'^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS recurring_mandate_id VARCHAR(128)^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS stored_payment_method_id VARCHAR(128)^^^
```

### 1.2 `billing_subscription_renewals` Table
```sql
CREATE TABLE IF NOT EXISTS billing_subscription_renewals (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    renewal_occurrence_ref VARCHAR(128) NOT NULL,
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    scheduled_renewal_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    plan_code VARCHAR(100),
    billing_interval VARCHAR(30) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    pricing_snapshot_json TEXT,
    payment_transaction_id BIGINT,
    provider VARCHAR(32) NOT NULL DEFAULT 'RAZORPAY',
    provider_order_id VARCHAR(128),
    provider_payment_id VARCHAR(128),
    idempotency_key VARCHAR(128),
    mandate_id VARCHAR(128),
    payment_method_token VARCHAR(128),
    attempt_count INT NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    locked_by VARCHAR(128),
    locked_until TIMESTAMP WITHOUT TIME ZONE,
    failure_category VARCHAR(64),
    failure_reason VARCHAR(500),
    reconciliation_status VARCHAR(32),
    reconciliation_notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sub_renewal_occurrence UNIQUE (subscription_id, period_start, period_end),
    CONSTRAINT uq_renewal_occurrence_ref UNIQUE (renewal_occurrence_ref)
)^^^

CREATE INDEX IF NOT EXISTS idx_renewal_sub_id ON billing_subscription_renewals (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_account_id ON billing_subscription_renewals (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_status ON billing_subscription_renewals (status, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_scheduled ON billing_subscription_renewals (scheduled_renewal_time)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_lock ON billing_subscription_renewals (locked_until)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_created ON billing_subscription_renewals (created_at DESC)^^^
```

---

## 2. Integrity & Concurrency Protections
- `uq_sub_renewal_occurrence (subscription_id, period_start, period_end)` prevents duplicate renewal records for the same period.
- `uq_renewal_occurrence_ref (renewal_occurrence_ref)` guarantees immutable single-occurrence identity.
- Optimistic locking via `@Version` (`version` column) prevents race conditions during status transitions.
