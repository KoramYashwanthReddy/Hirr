# Module 54: Database Migration and Snapshot Schema Specification

---

### 1. Migration Overview

- **Script Path**: `src/main/resources/db/manual/V61_3__billing_retention_and_cohort_snapshots.sql`
- **Target Table**: `billing_retention_snapshots`
- **Purpose**: Durable snapshot persistence for retention metrics, cohort matrices, and renewal performance aggregates to eliminate redundant computation of historical lifecycle data.

---

### 2. SQL DDL Specification

```sql
CREATE TABLE IF NOT EXISTS billing_retention_snapshots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    snapshot_date DATE NOT NULL,
    period_type VARCHAR(32) NOT NULL DEFAULT 'MONTHLY',
    cohort_type VARCHAR(64) NOT NULL DEFAULT 'ACTIVATION_MONTH',
    customer_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    subscription_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    customer_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 100.0000,
    subscription_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 100.0000,
    renewal_success_rate NUMERIC(7, 4) NOT NULL DEFAULT 100.0000,
    renewal_failure_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    trial_conversion_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    reactivation_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    gross_revenue_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    net_revenue_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 100.0000,
    starting_customers INT NOT NULL DEFAULT 0,
    lost_customers INT NOT NULL DEFAULT 0,
    retained_customers INT NOT NULL DEFAULT 0,
    starting_subscriptions INT NOT NULL DEFAULT 0,
    churned_subscriptions INT NOT NULL DEFAULT 0,
    retained_subscriptions INT NOT NULL DEFAULT 0,
    churned_mrr NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    metadata JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_billing_retention_snapshot UNIQUE (snapshot_date, period_type, cohort_type)
);

CREATE INDEX IF NOT EXISTS idx_retention_snapshot_date ON billing_retention_snapshots (snapshot_date);
CREATE INDEX IF NOT EXISTS idx_retention_snapshot_period ON billing_retention_snapshots (period_type, cohort_type);
```

---

### 3. Deduplication and Idempotency Rules

1. **Composite Unique Constraint**:
   - `CONSTRAINT uq_billing_retention_snapshot UNIQUE (snapshot_date, period_type, cohort_type)` prevents duplicate daily/monthly snapshots.
2. **Upsert Semantics**:
   - In `SubscriptionRetentionAnalyticsServiceImpl.generateSnapshot()`, existing records matching `(snapshotDate, periodType, cohortType)` are fetched and updated in-place, ensuring backfill and recalculation operations are completely idempotent.
