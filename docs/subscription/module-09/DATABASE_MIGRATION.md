# Database Migration Specification — Module 09

## Plan Upgrade, Downgrade & Proration Engine (Section 45.6)

### 1. Overview
The database changes for Module 09 are applied non-destructively to `schema.sql` under Section 45.6 using the established delimiter `^^^`. Existing data in `billing_subscriptions`, `billing_invoices`, and `billing_payment_transactions` remains completely intact.

---

### 2. SQL DDL Statements

```sql
-- ============================================================
-- 45.6 SUBSCRIPTION PLAN CHANGE & PRORATION ENGINE (MODULE 09)
-- ============================================================
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_id BIGINT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_version_id BIGINT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_change_operation_id BIGINT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_effective_date TIMESTAMP WITHOUT TIME ZONE^^^
CREATE INDEX IF NOT EXISTS idx_sub_pending_plan ON billing_subscriptions (pending_plan_id)^^^

CREATE TABLE IF NOT EXISTS billing_plan_change_operations (
    id BIGSERIAL PRIMARY KEY,
    operation_key VARCHAR(100) NOT NULL UNIQUE,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    previous_plan_id BIGINT NOT NULL,
    previous_plan_version_id BIGINT,
    target_plan_id BIGINT NOT NULL,
    target_plan_version_id BIGINT,
    change_type VARCHAR(40) NOT NULL,
    change_timing VARCHAR(40) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'REQUESTED',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    previous_plan_price NUMERIC(12, 2) NOT NULL,
    target_plan_price NUMERIC(12, 2) NOT NULL,
    prorated_unused_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    prorated_charge_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    net_amount_due NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    credit_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    period_start_snapshot TIMESTAMP WITHOUT TIME ZONE,
    period_end_snapshot TIMESTAMP WITHOUT TIME ZONE,
    effective_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    provider_payment_id VARCHAR(100),
    transaction_id BIGINT,
    invoice_id BIGINT,
    idempotency_key VARCHAR(100),
    initiated_by VARCHAR(150),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_plan_change_sub ON billing_plan_change_operations (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_plan_change_status ON billing_plan_change_operations (status)^^^
CREATE INDEX IF NOT EXISTS idx_plan_change_account ON billing_plan_change_operations (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_plan_change_idempotency ON billing_plan_change_operations (idempotency_key)^^^
```

---

### 3. Verification & Index Justification
1. `uq_plan_change_op_key`: Guarantees idempotency and prevents duplicate operation identifiers.
2. `idx_sub_pending_plan`: Optimizes queries checking for scheduled changes during cycle renewals.
3. `idx_plan_change_sub`: Accelerates customer plan-change history retrievals.
4. `idx_plan_change_idempotency`: Enables fast O(1) deduplication of confirmed operations.
