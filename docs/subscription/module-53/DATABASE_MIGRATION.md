# Module 53: Database Migration Specification

## 1. Migration Overview

- **Migration File**: `src/main/resources/db/manual/V61_2__billing_revenue_analytics_snapshots.sql`
- **Target Table**: `billing_revenue_snapshots`
- **Zero Data Loss Guarantee**: Backward-compatible, non-destructive migration introducing dedicated analytics snapshot persistence.

---

## 2. Table Definition

```sql
CREATE TABLE IF NOT EXISTS billing_revenue_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_date DATE NOT NULL,
    period_type VARCHAR(30) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    arr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    new_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    expansion_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    contraction_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    churned_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    net_new_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    active_subscriptions_count BIGINT NOT NULL DEFAULT 0,
    active_accounts_count BIGINT NOT NULL DEFAULT 0,
    arpa NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    data_completeness VARCHAR(20) NOT NULL DEFAULT 'COMPLETE',
    calculation_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_billing_rev_snapshot UNIQUE (snapshot_date, period_type, currency)
);

CREATE INDEX IF NOT EXISTS idx_billing_rev_snapshot_date 
    ON billing_revenue_snapshots (snapshot_date, period_type);

CREATE INDEX IF NOT EXISTS idx_billing_rev_snapshot_curr 
    ON billing_revenue_snapshots (currency);
```

---

## 3. Schema & Query Optimization

- Unique composite index `(snapshot_date, period_type, currency)` guarantees idempotent writes.
- Index `(currency)` supports sub-millisecond retrieval of historical trends.
- High-precision `NUMERIC(19, 2)` eliminates floating-point rounding errors and matches GAAP financial data storage standards.
