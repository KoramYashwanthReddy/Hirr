# Module 30: Database Migration Specification

## Section 70 Schema Migration (`src/main/resources/schema.sql`)

### 1. `billing_usage_period_summaries`
```sql
CREATE TABLE IF NOT EXISTS billing_usage_period_summaries (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    subscription_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'OPEN',
    raw_usage_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    adjustments_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    net_usage_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    included_allowance NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_applied NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    total_effective_allowance NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    unused_allowance NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    overage_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    is_overage_billed BOOLEAN NOT NULL DEFAULT FALSE,
    recalculation_count INTEGER NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(200),
    closed_at TIMESTAMP WITHOUT TIME ZONE,
    closed_by VARCHAR(100),
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_period_summary_acc_metric_period UNIQUE (billing_account_id, metric_key, period_start, period_end)
);
```

### 2. `billing_usage_rollovers`
```sql
CREATE TABLE IF NOT EXISTS billing_usage_rollovers (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    metric_key VARCHAR(100) NOT NULL,
    source_period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    source_period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    target_period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    target_period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    rollover_quantity_granted NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_quantity_consumed NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_quantity_expired NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_usage_rollover_source UNIQUE (billing_account_id, metric_key, source_period_start, source_period_end)
);
```

### 3. `billing_overage_policies`
```sql
CREATE TABLE IF NOT EXISTS billing_overage_policies (
    id BIGSERIAL PRIMARY KEY,
    metric_key VARCHAR(100) NOT NULL,
    plan_id BIGINT,
    plan_code VARCHAR(100),
    billing_account_id BIGINT,
    is_overage_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    unit_price NUMERIC(12, 4) NOT NULL DEFAULT 0.0000,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    pricing_unit VARCHAR(50) NOT NULL DEFAULT 'unit',
    rounding_mode VARCHAR(30) NOT NULL DEFAULT 'HALF_UP',
    min_billable_quantity NUMERIC(18, 4) NOT NULL DEFAULT 1.0000,
    max_charge_cap NUMERIC(12, 2),
    requires_admin_approval BOOLEAN NOT NULL DEFAULT FALSE,
    requires_customer_authorization BOOLEAN NOT NULL DEFAULT FALSE,
    rollover_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    max_rollover_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_expiry_periods INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);
```

### 4. `billing_usage_overages`
```sql
CREATE TABLE IF NOT EXISTS billing_usage_overages (
    id BIGSERIAL PRIMARY KEY,
    period_summary_id BIGINT REFERENCES billing_usage_period_summaries(id),
    billing_account_id BIGINT NOT NULL,
    subscription_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    overage_quantity NUMERIC(18, 4) NOT NULL,
    billable_quantity NUMERIC(18, 4) NOT NULL,
    unit_price NUMERIC(12, 4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    total_charge NUMERIC(12, 2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'CALCULATED',
    approved_by VARCHAR(100),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    invoice_id BIGINT,
    invoice_line_id BIGINT,
    notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_usage_overage_summary UNIQUE (period_summary_id)
);
```

### 5. `billing_usage_reconciliation_logs`
```sql
CREATE TABLE IF NOT EXISTS billing_usage_reconciliation_logs (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    metric_key VARCHAR(100) NOT NULL,
    period_summary_id BIGINT,
    discrepancy_type VARCHAR(50) NOT NULL,
    expected_quantity NUMERIC(18, 4),
    actual_quantity NUMERIC(18, 4),
    status VARCHAR(30) NOT NULL DEFAULT 'DETECTED',
    action_taken VARCHAR(500),
    resolved_by VARCHAR(100),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```
