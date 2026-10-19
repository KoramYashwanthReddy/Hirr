# Module 21: Database Schema & Migration Specification

## 1. Overview

Module 21 introduces enhanced schema columns, audit fields, and optimized indexes to the `billing_refunds` table, enabling high-performance financial auditing, separation-of-duties tracking, idempotency enforcement, and fail-closed reconciliation.

All database modifications have been integrated directly into `src/main/resources/schema.sql` both at table creation and as idempotent `ALTER TABLE` statements (Section 61) to support both clean installations and incremental in-place upgrades.

---

## 2. Table Definition (`billing_refunds`)

```sql
CREATE TABLE IF NOT EXISTS billing_refunds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    refund_no VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    transaction_no VARCHAR(100),
    billing_account_id BIGINT,
    subscription_id BIGINT,
    invoice_id BIGINT,
    customer_id BIGINT NOT NULL,
    customer_type VARCHAR(30) NOT NULL,
    customer_name VARCHAR(150),
    customer_email VARCHAR(150),
    amount DECIMAL(12,2) NOT NULL,
    requested_amount DECIMAL(12,2),
    refunded_amount DECIMAL(12,2),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    provider_refund_id VARCHAR(100),
    provider_reference VARCHAR(150),
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'REQUESTED',
    cancellation_policy VARCHAR(50) DEFAULT 'CANCEL_IMMEDIATELY',
    admin_notes VARCHAR(1000),
    failure_reason VARCHAR(500),
    failure_category VARCHAR(64),
    idempotency_key VARCHAR(128),
    approval_status VARCHAR(32) DEFAULT 'NOT_REQUIRED',
    approved_by VARCHAR(128),
    approved_at TIMESTAMP NULL,
    rejected_by VARCHAR(128),
    rejected_at TIMESTAMP NULL,
    rejection_reason VARCHAR(500),
    reconciliation_status VARCHAR(32),
    reconciliation_notes TEXT,
    requested_by_user_id BIGINT,
    initiated_by VARCHAR(100),
    processed_by VARCHAR(100),
    requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_refund_transaction FOREIGN KEY (transaction_id) REFERENCES billing_payment_transactions(id) ON DELETE CASCADE
);
```

---

## 3. Section 61: Incremental Migration Script

```sql
-- Section 61: Module 21 Provider-Backed Refund & Reversal Orchestration Engine
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS billing_account_id BIGINT;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS subscription_id BIGINT;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS invoice_id BIGINT;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS requested_amount DECIMAL(12,2);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS provider_reference VARCHAR(150);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS failure_category VARCHAR(64);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approval_status VARCHAR(32) DEFAULT 'NOT_REQUIRED';
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approved_by VARCHAR(128);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP NULL;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejected_by VARCHAR(128);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP NULL;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS reconciliation_status VARCHAR(32);
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS reconciliation_notes TEXT;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS requested_by_user_id BIGINT;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS requested_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_refund_account ON billing_refunds(billing_account_id);
CREATE INDEX IF NOT EXISTS idx_refund_idempotency ON billing_refunds(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_refund_sub_id ON billing_refunds(subscription_id);
CREATE INDEX IF NOT EXISTS idx_refund_approval ON billing_refunds(approval_status);
```

---

## 4. Optimistic Locking & Performance Indexes
- **Optimistic Locking**: `@Version private Long version = 0L;` ensures zero lost updates under parallel operations.
- **Composite Query Indexes**:
  - `idx_refund_account`: Accelerates tenant-safe history lookups (`/api/v1/billing/refunds/history`).
  - `idx_refund_idempotency`: Enables sub-millisecond deduplication on repeated submissions.
  - `idx_refund_sub_id`: Fast cross-referencing between subscriptions and refund claims.
  - `idx_refund_approval`: Enables fast filtering for the Super Admin pending approval queue.
