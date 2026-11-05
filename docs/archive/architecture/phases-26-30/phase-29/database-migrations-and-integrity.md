# Module 29 — Database Migrations and Integrity

## 1. Executive Summary

Module 29 introduces persistent schemas and database integrity constraints to support payment event processing, subscription reconciliation, and dispute auditing. All changes are codified in Flyway/manual SQL migration `V128_1__subscription_reconciliation_and_payment_events.sql`.

Key schema additions:
1. `provider_subscription_id` column added to `subscriptions` with a dedicated index.
2. New audit table: `billing_subscription_reconciliation_audits` with comprehensive indexing on `(company_id, subscription_id)` and `created_at`.
3. Support for `RECONCILIATION_REQUIRED` status across webhook inbox processing.
4. Preserved PostgreSQL default configuration on port 5432.

---

## 2. Entity-Relationship Model

```mermaid
erDiagram
    subscriptions ||--o{ billing_subscription_reconciliation_audits : "generates audit"
    billing_webhook_events ||--o{ billing_subscription_reconciliation_audits : "replayed in"
    subscriptions ||--o{ transactional_outbox : "emits events"

    subscriptions {
        bigint id PK
        bigint company_id FK
        bigint plan_id FK
        varchar status
        timestamp current_period_start
        timestamp current_period_end
        varchar provider_subscription_id "NEW"
        varchar recurring_mandate_id
        bigint pending_plan_id
        timestamp pending_plan_effective_date
    }

    billing_subscription_reconciliation_audits {
        bigint id PK
        bigint company_id
        bigint subscription_id FK
        varchar previous_status
        varchar reconciled_status
        varchar discrepancy_type
        varchar action_taken
        text details
        varchar correlation_id
        varchar triggered_by
        timestamp created_at
    }

    billing_webhook_events {
        varchar event_id PK
        varchar provider
        varchar provider_event_id
        varchar event_type
        varchar status
        text raw_payload
        boolean signature_valid
        varchar failure_category
        text failure_reason
        int retry_count
        timestamp created_at
    }
```

---

## 3. Migration Script Breakdown (`V128_1`)

```sql
-- 1. Ensure provider_subscription_id column exists on subscriptions
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'subscriptions' AND column_name = 'provider_subscription_id'
    ) THEN
        ALTER TABLE subscriptions ADD COLUMN provider_subscription_id VARCHAR(100);
    END IF;
END $$;

-- 2. Index for fast webhook resolution by provider subscription ID
CREATE INDEX IF NOT EXISTS idx_subscriptions_provider_sub_id 
    ON subscriptions (provider_subscription_id);

-- 3. Dedicated audit table for reconciliation runs and drift healing
CREATE TABLE IF NOT EXISTS billing_subscription_reconciliation_audits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    subscription_id BIGINT NOT NULL,
    previous_status VARCHAR(50),
    reconciled_status VARCHAR(50) NOT NULL,
    discrepancy_type VARCHAR(100) NOT NULL,
    action_taken VARCHAR(100) NOT NULL,
    details TEXT,
    correlation_id VARCHAR(100),
    triggered_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_reconciliation_audits_sub_company 
    ON billing_subscription_reconciliation_audits (company_id, subscription_id);

CREATE INDEX IF NOT EXISTS idx_reconciliation_audits_created 
    ON billing_subscription_reconciliation_audits (created_at DESC);
```

---

## 4. Integrity Invariants & Constraints

1. **Foreign Reference Integrity**: The audit table tracks `company_id` and `subscription_id` to maintain historical lineage even if the subscription entity is later modified.
2. **Deterministic Status Enum**: Status values stored in `billing_webhook_events` and `subscriptions` match Java enum names (`ACCEPTED`, `PROCESSING`, `PROCESSED`, `FAILED`, `RETRY_SCHEDULED`, `DEAD_LETTERED`, `RECONCILIATION_REQUIRED`, `DUPLICATE`).
3. **Audit Immutability**: No `UPDATE` or `DELETE` statements are ever executed against `billing_subscription_reconciliation_audits`. Audit records are strictly append-only.

