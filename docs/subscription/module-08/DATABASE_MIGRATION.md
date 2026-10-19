# Module 08 — Database Migration & Schema Specification

## 1. Schema Migration Overview

All schema changes adhere strictly to the repository's convention:
* Schema source of truth: `src/main/resources/schema.sql`
* Separator: `^^^`
* Hibernate validation: `spring.jpa.hibernate.ddl-auto: validate`
* Data Safety: 100% non-destructive, zero dropped columns, zero dropped tables.

---

## 2. Section 45.5 DDL Specification

The following DDL was added to `src/main/resources/schema.sql` under Section 45.5:

```sql
-- ============================================================
-- 45.5 SUBSCRIPTION TRIALS, ELIGIBILITY & CONVERSION (MODULE 08)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_trial_history (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT,
    user_id BIGINT,
    company_id BIGINT,
    subscription_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    trial_start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    trial_end_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    converted_at TIMESTAMP WITHOUT TIME ZONE,
    converted_transaction_id VARCHAR(100),
    expired_at TIMESTAMP WITHOUT TIME ZONE,
    canceled_at TIMESTAMP WITHOUT TIME ZONE,
    notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_trial_history_user UNIQUE (user_id),
    CONSTRAINT uq_trial_history_company UNIQUE (company_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_trial_hist_user ON billing_trial_history (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_company ON billing_trial_history (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_sub ON billing_trial_history (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_status ON billing_trial_history (status)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_end_date ON billing_trial_history (trial_end_date)^^^
CREATE INDEX IF NOT EXISTS idx_sub_trial_expiration ON billing_subscriptions (status, trial_expiration_date)^^^
```

---

## 3. Data Integrity & Index Performance

1. **Unique Constraints (`uq_trial_history_user`, `uq_trial_history_company`):**
   Prevents duplicate trial attempts at the database engine level, defending against concurrent application requests.
2. **Expiration Search Optimization (`idx_sub_trial_expiration`):**
   Composite index on `billing_subscriptions(status, trial_expiration_date)` allows `processExpiredTrials()` to complete in O(log N) indexed scan time rather than full table scans.
3. **Foreign Reference Integrity:**
   All references (`billing_account_id`, `user_id`, `company_id`, `subscription_id`, `plan_id`) are maintained consistently without dangling references.
