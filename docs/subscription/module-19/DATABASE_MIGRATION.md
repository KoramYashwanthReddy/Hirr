# HirrApp Module 19 — Database Migration & Schema Specification

## 1. Migration Overview

All schema additions for Module 19 were added in `src/main/resources/schema.sql` under **Section 59: Subscription Cancellation, Expiration & Grace-Period Engine**.

---

## 2. DDL Specifications

```sql
-- =========================================================================
-- SECTION 59: Module 19 - Subscription Cancellation, Expiration & Grace-Period Engine
-- =========================================================================

-- Extend billing_subscriptions with cancellation tracking
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS scheduled_cancellation_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS cancellation_effective_date TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS cancellation_feedback VARCHAR(1000);

-- Table for subscription cancellation requests & executions
CREATE TABLE IF NOT EXISTS billing_subscription_cancellations (
    id BIGSERIAL PRIMARY KEY,
    cancellation_ref VARCHAR(128) NOT NULL,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    customer_type VARCHAR(32) NOT NULL DEFAULT 'COMPANY',
    cancellation_type VARCHAR(32) NOT NULL, -- 'END_OF_PERIOD', 'IMMEDIATE'
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED', -- 'SCHEDULED', 'COMPLETED', 'REVOKED'
    reason_category VARCHAR(64),
    reason_details VARCHAR(1000),
    requested_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    requested_by VARCHAR(128) NOT NULL,
    scheduled_effective_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    executed_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_by VARCHAR(128),
    metadata_json TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_cancellation_ref UNIQUE (cancellation_ref),
    CONSTRAINT fk_cancellation_sub FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cancel_sub_id ON billing_subscription_cancellations(subscription_id);
CREATE INDEX IF NOT EXISTS idx_cancel_account_id ON billing_subscription_cancellations(billing_account_id);
CREATE INDEX IF NOT EXISTS idx_cancel_status_effective ON billing_subscription_cancellations(status, scheduled_effective_date);
CREATE INDEX IF NOT EXISTS idx_cancel_created_at ON billing_subscription_cancellations(created_at DESC);

-- Table for immutable subscription lifecycle event audit history
CREATE TABLE IF NOT EXISTS billing_subscription_lifecycle_events (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    effective_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    reason VARCHAR(1000),
    actor VARCHAR(128) NOT NULL DEFAULT 'SYSTEM',
    metadata_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_lifecycle_event_sub_id ON billing_subscription_lifecycle_events(subscription_id);
CREATE INDEX IF NOT EXISTS idx_lifecycle_event_account_id ON billing_subscription_lifecycle_events(billing_account_id);
CREATE INDEX IF NOT EXISTS idx_lifecycle_event_type ON billing_subscription_lifecycle_events(event_type);
CREATE INDEX IF NOT EXISTS idx_lifecycle_event_created_at ON billing_subscription_lifecycle_events(created_at DESC);
```

---

## 3. Index Justification

1. `idx_cancel_status_effective`: Enables the background scheduler to perform index scans for `status = 'SCHEDULED' AND scheduled_effective_date <= :now` without full table scans.
2. `idx_lifecycle_event_sub_id`: Accelerates customer and Super Admin lifecycle history queries (`/history`).
3. `idx_sub_scheduled_cancellation` on `billing_subscriptions`: Optimized query plan for finding due scheduled cancellations.
