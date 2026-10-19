# Module 28: Database Migration

## 1. Schema Extensions in `src/main/resources/schema.sql`

The persistence infrastructure for Module 28 was added under **Section 68: MODULE 28: USAGE METERING & CONSUMPTION RECORDING ENGINE**.

### 1.1 `billing_usage_metrics`
Metric definition registry:
```sql
CREATE TABLE IF NOT EXISTS billing_usage_metrics (
    id BIGSERIAL PRIMARY KEY,
    metric_key VARCHAR(100) NOT NULL UNIQUE,
    display_name VARCHAR(255) NOT NULL,
    description TEXT,
    measurement_unit VARCHAR(50) NOT NULL,
    metric_type VARCHAR(50) NOT NULL DEFAULT 'EVENT',
    aggregation_method VARCHAR(50) NOT NULL DEFAULT 'SUM',
    is_billable BOOLEAN NOT NULL DEFAULT TRUE,
    is_quota_limited BOOLEAN NOT NULL DEFAULT TRUE,
    account_scope VARCHAR(50) NOT NULL DEFAULT 'COMPANY',
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);
```

### 1.2 `billing_usage_records`
Immutable, append-only consumption events:
```sql
CREATE TABLE IF NOT EXISTS billing_usage_records (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    company_id BIGINT,
    user_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    quantity NUMERIC(18, 4) NOT NULL DEFAULT 1.0000,
    measurement_unit VARCHAR(50) NOT NULL,
    event_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    source_type VARCHAR(100) NOT NULL,
    source_event_id VARCHAR(255),
    idempotency_key VARCHAR(255) NOT NULL,
    resource_id VARCHAR(255),
    billing_period_start TIMESTAMP WITHOUT TIME ZONE,
    billing_period_end TIMESTAMP WITHOUT TIME ZONE,
    subscription_id BIGINT,
    status VARCHAR(50) NOT NULL DEFAULT 'RECORDED',
    reversal_of_record_id BIGINT,
    metadata_json TEXT,
    CONSTRAINT uq_usage_record_idempotency UNIQUE (billing_account_id, metric_key, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_usage_records_account_metric ON billing_usage_records(billing_account_id, metric_key);
CREATE INDEX IF NOT EXISTS idx_usage_records_timestamp ON billing_usage_records(event_timestamp);
CREATE INDEX IF NOT EXISTS idx_usage_records_company ON billing_usage_records(company_id);
```

### 1.3 `billing_usage_adjustments`
Audited manual reversals and corrections:
```sql
CREATE TABLE IF NOT EXISTS billing_usage_adjustments (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    original_record_id BIGINT REFERENCES billing_usage_records(id) ON DELETE SET NULL,
    adjustment_quantity NUMERIC(18, 4) NOT NULL,
    reason TEXT NOT NULL,
    adjusted_by_email VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'APPLIED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_usage_adj_account ON billing_usage_adjustments(billing_account_id);
```

---

## 2. Seed Data
Standard metrics were safely seeded with `ON CONFLICT (metric_key) DO NOTHING`:
- `job_postings`
- `resume_parses`
- `resume_exports`
- `ai_requests`
- `automation_runs`
- `api_requests`
- `recruiter_seats`
- `candidate_searches`
