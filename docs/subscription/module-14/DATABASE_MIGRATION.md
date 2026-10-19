# Module 14: Database Schema & Migration Specification

## 1. Schema Migration Overview

The durable webhook ingestion pipeline relies on a dedicated persistent audit and processing table: `billing_webhook_events`.

The DDL is defined in `src/main/resources/schema.sql` under Section 54.1.

---

## 2. Table Definition: `billing_webhook_events`

```sql
CREATE TABLE IF NOT EXISTS billing_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(64) NOT NULL,
    provider_event_id VARCHAR(128) NOT NULL,
    event_type VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACCEPTED',
    provider_order_id VARCHAR(128),
    provider_payment_id VARCHAR(128),
    payment_transaction_id VARCHAR(64),
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    last_attempt_at TIMESTAMP WITH TIME ZONE,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    processed_at TIMESTAMP WITH TIME ZONE,
    error_category VARCHAR(64),
    error_message TEXT,
    payload_hash VARCHAR(128),
    payload TEXT,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_billing_webhook_provider_event UNIQUE (provider, provider_event_id)
);
```

---

## 3. Indexes & Constraints

### 3.1 Unique Deduplication Constraint
- **`uq_billing_webhook_provider_event (provider, provider_event_id)`**:
  - Enforces database-level uniqueness across incoming webhook events per provider.
  - Prevents race conditions and duplicate insertions under high concurrency.
  - Catches duplicate deliveries gracefully without application-level distributed locks.

### 3.2 Performance Indexes
- **`idx_billing_webhook_status_retry (status, next_retry_at)`**:
  - Optimizes the background scheduler query for pending retry events (`RETRY_SCHEDULED` where `next_retry_at <= now()`).
- **`idx_billing_webhook_txn (payment_transaction_id)`**:
  - Fast lookup when correlating events with internal payment transactions.
- **`idx_billing_webhook_received (received_at DESC)`**:
  - Accelerates Super Admin paginated operational listings.
- **`idx_billing_webhook_prov_ord_pay (provider, provider_order_id, provider_payment_id)`**:
  - Allows quick resolution during event reconciliation.
