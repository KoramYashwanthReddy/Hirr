# HirrApp Subscription Platform — Module 04: Database Migration & Schema Compatibility

## 1. Schema DDL Strategy

All database changes for Module 04 adhere to PostgreSQL and Hibernate `ddl-auto: validate` standards, managed through `schema.sql` with statement separator `^^^`.

### Migration Script:
```sql
-- 1. Create Immutable Plan Versions Table
CREATE TABLE IF NOT EXISTS billing_plan_versions (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    plan_code VARCHAR(100) NOT NULL,
    version_number INTEGER NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    audience VARCHAR(30) NOT NULL,
    billing_interval VARCHAR(30) NOT NULL,
    price NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    trial_period_days INTEGER DEFAULT 0,
    features_json TEXT,
    feature_limits_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    effective_start_date TIMESTAMP WITHOUT TIME ZONE,
    effective_end_date TIMESTAMP WITHOUT TIME ZONE,
    change_summary VARCHAR(500),
    published_at TIMESTAMP WITHOUT TIME ZONE,
    published_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_plan_version_number UNIQUE (plan_id, version_number)
)^^^

-- 2. Indexes for Performance & Search
CREATE INDEX IF NOT EXISTS idx_plan_version_plan_id ON billing_plan_versions (plan_id)^^^
CREATE INDEX IF NOT EXISTS idx_plan_version_status ON billing_plan_versions (status)^^^
CREATE INDEX IF NOT EXISTS idx_plan_version_effective ON billing_plan_versions (effective_start_date, effective_end_date)^^^

-- 3. Extend Existing Plan & Subscription Tables Safely
ALTER TABLE billing_subscription_plans ADD COLUMN IF NOT EXISTS current_version_number INTEGER DEFAULT 1^^^
ALTER TABLE billing_subscription_plans ADD COLUMN IF NOT EXISTS active_version_id BIGINT^^^

ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS plan_version_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_sub_plan_version ON billing_subscriptions (plan_version_id)^^^
```

---

## 2. Zero Data Loss & Backward Compatibility

1. **Non-Destructive Execution:** Existing rows in `billing_subscription_plans` and `billing_subscriptions` remain completely intact. No foreign keys were dropped or re-created.
2. **On-the-Fly Baseline Bootstrapping:** If a legacy plan in `billing_subscription_plans` does not have a corresponding `billing_plan_versions` record, `PlanCatalogServiceImpl.ensurePlanHasVersions(plan)` synthesizes Version 1 with status `PUBLISHED` mirroring the existing plan attributes.
3. **Rollback Strategy:** The new table and columns are purely additive. In the event of a rollback, application code can ignore `plan_version_id` without breaking existing `plan_id` queries.
