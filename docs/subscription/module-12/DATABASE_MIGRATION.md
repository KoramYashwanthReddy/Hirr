# Module 12 — Database Migrations and Schema Reconciliation

## 1. Migration Overview

Module 12 introduces durable persistence for checkout sessions through `billing_checkout_sessions` defined in Section 45.9 of `schema.sql`.

---

## 2. DDL Specification (`schema.sql` Section 45.9)

```sql
-- ============================================================
-- 45.9 SECURE CHECKOUT & PAYMENT ORDER ORCHESTRATION ENGINE (MODULE 12)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_checkout_sessions (
    id BIGSERIAL PRIMARY KEY,
    checkout_reference VARCHAR(100) NOT NULL UNIQUE,
    billing_account_id BIGINT NOT NULL,
    user_id BIGINT,
    company_id BIGINT,
    operation_type VARCHAR(50) NOT NULL DEFAULT 'NEW_SUBSCRIPTION',
    subscription_id BIGINT,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    plan_code VARCHAR(100) NOT NULL,
    plan_name VARCHAR(150) NOT NULL,
    billing_interval VARCHAR(30) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'CREATED',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    base_amount NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    proration_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    payable_amount NUMERIC(12, 2) NOT NULL,
    coupon_code VARCHAR(50),
    pricing_snapshot_json TEXT,
    provider VARCHAR(50) NOT NULL DEFAULT 'RAZORPAY',
    provider_order_id VARCHAR(150),
    payment_transaction_id BIGINT,
    idempotency_key VARCHAR(128),
    failure_category VARCHAR(64),
    failure_reason VARCHAR(500),
    client_ip VARCHAR(64),
    user_agent VARCHAR(500),
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    confirmed_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_chk_reference ON billing_checkout_sessions (checkout_reference)^^^
CREATE INDEX IF NOT EXISTS idx_chk_billing_account ON billing_checkout_sessions (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_chk_user_id ON billing_checkout_sessions (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_chk_company_id ON billing_checkout_sessions (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_chk_status ON billing_checkout_sessions (status)^^^
CREATE INDEX IF NOT EXISTS idx_chk_provider_order ON billing_checkout_sessions (provider_order_id)^^^
CREATE INDEX IF NOT EXISTS idx_chk_idempotency ON billing_checkout_sessions (billing_account_id, idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_chk_expires ON billing_checkout_sessions (status, expires_at)^^^
```

---

## 3. Data Integrity & Concurrency

- **Optimistic Concurrency**: Protected by `@Version private Long version = 0L;` preventing concurrent race conditions.
- **Unique Checkout Reference**: `uq_checkout_reference` ensures no ambiguous public references.
- **Idempotency Index**: Composite index `(billing_account_id, idempotency_key)` allows high-performance deduplication.
- **Expiration Index**: Composite index `(status, expires_at)` enables rapid background sweeps by `processExpiredCheckouts()`.
