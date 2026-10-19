# HirrApp Subscription Platform — Module 06: Database Migration & Schema Design

## 1. Migration Strategy & Zero Data Loss Principles

Module 06 establishes explicit billing account records without altering or dropping existing tables.
1. **Backward Compatibility**: Existing primary keys, user accounts, and company organizations remain unaltered.
2. **Nullable Evolution**: `billing_account_id` is introduced as a nullable scalar foreign reference on `billing_subscriptions` and `billing_invoices`, ensuring that existing running workloads continue uninterrupted.
3. **Hibernate DDL Validation**: The table and column definitions in `schema.sql` conform precisely to JPA entities (`spring.jpa.hibernate.ddl-auto: validate`).

---

## 2. DDL Schema Definition: `billing_accounts`

Added in Section 45.3 of `src/main/resources/schema.sql`:

```sql
-- Section 45.3: Module 06 - Billing Accounts & Multi-Tenant Ownership
CREATE TABLE IF NOT EXISTS billing_accounts (
    id BIGSERIAL PRIMARY KEY,
    account_number VARCHAR(100) NOT NULL UNIQUE,
    account_type VARCHAR(30) NOT NULL,
    user_id BIGINT,
    company_id BIGINT,
    billing_name VARCHAR(150) NOT NULL,
    billing_email VARCHAR(150) NOT NULL,
    billing_phone VARCHAR(30),
    billing_address VARCHAR(500),
    tax_id VARCHAR(50),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_billing_account_user UNIQUE (user_id, account_type),
    CONSTRAINT uq_billing_account_company UNIQUE (company_id, account_type)
)^^^

CREATE INDEX IF NOT EXISTS idx_billing_account_user ON billing_accounts (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_billing_account_company ON billing_accounts (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_billing_account_type ON billing_accounts (account_type)^^^
CREATE INDEX IF NOT EXISTS idx_billing_account_status ON billing_accounts (status)^^^

ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_sub_billing_account ON billing_subscriptions (billing_account_id)^^^

ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_invoice_billing_account ON billing_invoices (billing_account_id)^^^
```

---

## 3. Rollback & Disaster Recovery Considerations

If rollback is necessary:
- The `billing_account_id` columns on subscriptions and invoices are purely additive and nullable; dropping them does not corrupt core subscription operations.
- The `billing_accounts` table is decoupled from core authentication credentials; dropping it leaves `users` and `companies` tables untouched.
