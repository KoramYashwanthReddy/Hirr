# Module 29: Database Migration

## 1. Schema Extensions in `src/main/resources/schema.sql`

The persistence architecture for Module 29 was added under **Section 69: MODULE 29: QUOTA ENFORCEMENT & USAGE LIMIT EVALUATION ENGINE**.

### 1.1 `billing_quota_policies`
```sql
CREATE TABLE IF NOT EXISTS billing_quota_policies (
    id BIGSERIAL PRIMARY KEY,
    metric_key VARCHAR(100) NOT NULL,
    feature_key VARCHAR(100),
    plan_id BIGINT,
    plan_code VARCHAR(100),
    billing_account_id BIGINT,
    limit_type VARCHAR(50) NOT NULL DEFAULT 'COUNT',
    limit_quantity NUMERIC(18, 4) NOT NULL DEFAULT -1.0000,
    measurement_unit VARCHAR(50) NOT NULL,
    billing_period VARCHAR(50) NOT NULL DEFAULT 'MONTHLY',
    enforcement_mode VARCHAR(50) NOT NULL DEFAULT 'HARD_BLOCK',
    warning_threshold_percent NUMERIC(5, 2) NOT NULL DEFAULT 80.00,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    effective_start TIMESTAMP WITHOUT TIME ZONE,
    effective_end TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_quota_policy_metric ON billing_quota_policies (metric_key, status);
CREATE INDEX IF NOT EXISTS idx_quota_policy_plan ON billing_quota_policies (plan_id, status);
CREATE INDEX IF NOT EXISTS idx_quota_policy_account ON billing_quota_policies (billing_account_id, metric_key, status);
```

### 1.2 `billing_quota_reservations`
```sql
CREATE TABLE IF NOT EXISTS billing_quota_reservations (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    company_id BIGINT,
    user_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    reservation_key VARCHAR(200) NOT NULL,
    reserved_quantity NUMERIC(18, 4) NOT NULL DEFAULT 1.0000,
    status VARCHAR(30) NOT NULL DEFAULT 'RESERVED',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    committed_at TIMESTAMP WITHOUT TIME ZONE,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    release_reason VARCHAR(500),
    metadata_json TEXT,
    CONSTRAINT uq_quota_reservation_key UNIQUE (billing_account_id, metric_key, reservation_key)
);

CREATE INDEX IF NOT EXISTS idx_quota_res_acc_metric_status ON billing_quota_reservations (billing_account_id, metric_key, status, expires_at);
CREATE INDEX IF NOT EXISTS idx_quota_res_expires ON billing_quota_reservations (expires_at, status);
CREATE INDEX IF NOT EXISTS idx_quota_res_key ON billing_quota_reservations (reservation_key);
```

---

## 2. Seed Baseline Policies
Pre-seeded standard metric quota limits:
- `job_postings`: 10 active postings (`HARD_BLOCK`, `ACTIVE_RESOURCE`)
- `resume_parses`: 50 parses (`RESERVATION`, `COUNT`)
- `resume_exports`: 100 exports (`HARD_BLOCK`, `COUNT`)
- `ai_requests`: 25 requests (`RESERVATION`, `COUNT`)
- `automation_runs`: 200 executions (`HARD_BLOCK`, `COUNT`)
- `api_requests`: 1,000 calls (`HARD_BLOCK`, `COUNT`)
- `recruiter_seats`: 5 seats (`HARD_BLOCK`, `SEAT`)
- `candidate_searches`: 500 searches (`SOFT_WARNING`, `COUNT`)
