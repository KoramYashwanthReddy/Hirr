# HirrApp Subscription Platform — Module 05: Database Migration & Schema Design

## 1. Migration Strategy & Non-Destructive Invariants

HirrApp enforces strict enterprise database migration standards:
- **Zero Data Loss**: Existing rows in `billing_plans`, `billing_plan_versions`, `billing_subscriptions`, and `billing_invoices` are preserved untouched.
- **Idempotence & Safety**: Schema changes use `CREATE TABLE IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS`.
- **DDL Validation Compliance**: HirrApp runs Hibernate with `spring.jpa.hibernate.ddl-auto: validate`. The SQL schema matches `@Entity` definitions exactly in table names, column names, nullability, precision, and types.
- **Migration Statement Delimiter**: HirrApp uses `^^^` as the statement separator in `schema.sql`.

---

## 2. DDL Schema Definition: `billing_plan_price_history`

The following migration block was added under Section 45.2 of `src/main/resources/schema.sql`:

```sql
-- Section 45.2: Module 05 - Plan Price History & Advanced Pricing
CREATE TABLE IF NOT EXISTS billing_plan_price_history (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    plan_code VARCHAR(100) NOT NULL,
    plan_version_id BIGINT,
    amount NUMERIC(10, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    billing_interval VARCHAR(50) NOT NULL,
    pricing_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    effective_start_date TIMESTAMP NOT NULL,
    effective_end_date TIMESTAMP,
    superseded_price_id BIGINT,
    change_reason VARCHAR(500),
    created_by VARCHAR(255) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_price_history_plan FOREIGN KEY (plan_id) REFERENCES billing_plans(id) ON DELETE CASCADE,
    CONSTRAINT fk_price_history_version FOREIGN KEY (plan_version_id) REFERENCES billing_plan_versions(id) ON DELETE SET NULL,
    CONSTRAINT fk_price_history_superseded FOREIGN KEY (superseded_price_id) REFERENCES billing_plan_price_history(id) ON DELETE SET NULL
);
^^^

CREATE INDEX IF NOT EXISTS idx_price_history_plan_id ON billing_plan_price_history(plan_id);
^^^

CREATE INDEX IF NOT EXISTS idx_price_history_plan_code ON billing_plan_price_history(plan_code);
^^^

CREATE INDEX IF NOT EXISTS idx_price_history_effective ON billing_plan_price_history(plan_id, currency, billing_interval, status, effective_start_date, effective_end_date);
^^^

CREATE INDEX IF NOT EXISTS idx_price_history_status ON billing_plan_price_history(status);
^^^
```

---

## 3. Indexing & Query Optimization Rationale

1. **`idx_price_history_plan_id`**: Accelerates plan-specific price history lookups in administrative audit dashboards.
2. **`idx_price_history_plan_code`**: Powers checkout flows that resolve prices by user-facing plan code (e.g. `PRO-TIER`, `ENTERPRISE-YEARLY`).
3. **`idx_price_history_effective`**: Composite index matching point-in-time range filters `effective_start_date <= evalTime AND (effective_end_date IS NULL OR effective_end_date > evalTime)`.
4. **`idx_price_history_status`**: Optimizes scheduler scans that identify `SCHEDULED` price records due for activation.

---

## 4. Rollback Considerations

In the event of a rollback:
- Dropping `billing_plan_price_history` does not damage core catalog availability because `billing_plans.price` maintains the active price fallback.
- No columns were altered or dropped from `billing_plans` or `billing_subscriptions`.
