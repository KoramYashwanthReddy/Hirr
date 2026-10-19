# Database Migration Specification — Module 10

## Coupons, Promotions & Discount Rule Engine (Section 45.7)

### 1. Overview
The database changes for Module 10 are applied non-destructively to `schema.sql` under Section 45.7 using the established delimiter `^^^`. Existing data in `billing_subscriptions`, `billing_invoices`, and `billing_payment_transactions` remains completely intact.

---

### 2. SQL DDL Statements

```sql
-- ============================================================
-- 45.7 COUPONS, PROMOTIONS & DISCOUNT RULE ENGINE (MODULE 10)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_coupons (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    discount_type VARCHAR(30) NOT NULL,
    discount_value NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    max_discount_amount NUMERIC(12, 2),
    min_purchase_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    duration VARCHAR(30) NOT NULL DEFAULT 'ONCE',
    duration_in_months INT,
    global_redemption_limit INT,
    redemption_count INT NOT NULL DEFAULT 0,
    per_customer_redemption_limit INT NOT NULL DEFAULT 1,
    applicable_plan_ids VARCHAR(255),
    applicable_interval VARCHAR(30),
    applicable_audience VARCHAR(30),
    first_time_customer_only BOOLEAN NOT NULL DEFAULT FALSE,
    valid_from TIMESTAMP WITHOUT TIME ZONE,
    valid_until TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_coupon_code ON billing_coupons (code)^^^
CREATE INDEX IF NOT EXISTS idx_coupon_status ON billing_coupons (status)^^^
CREATE INDEX IF NOT EXISTS idx_coupon_validity ON billing_coupons (valid_from, valid_until)^^^

CREATE TABLE IF NOT EXISTS billing_coupon_redemptions (
    id BIGSERIAL PRIMARY KEY,
    redemption_key VARCHAR(100) NOT NULL UNIQUE,
    coupon_id BIGINT NOT NULL,
    coupon_code VARCHAR(50) NOT NULL,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    subscription_id BIGINT,
    transaction_id BIGINT,
    invoice_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RESERVED',
    original_amount NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL,
    final_amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    idempotency_key VARCHAR(100),
    reserved_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    applied_at TIMESTAMP WITHOUT TIME ZONE,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    release_reason VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_redemption_coupon FOREIGN KEY (coupon_id) REFERENCES billing_coupons(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_redemption_coupon ON billing_coupon_redemptions (coupon_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_user ON billing_coupon_redemptions (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_company ON billing_coupon_redemptions (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_sub ON billing_coupon_redemptions (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_status ON billing_coupon_redemptions (status)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_idempotency ON billing_coupon_redemptions (idempotency_key)^^^
```

---

### 3. Concurrency & Optimistic Locking Guarantee
- The `version` column in `billing_coupons` maps to `@Version private Long version;` on `CouponEntity`.
- When multiple concurrent checkout threads attempt to claim the final remaining redemption slot, JPA optimistic locking aborts the conflicting transaction with an `ObjectOptimisticLockingFailureException`, guaranteeing that `redemption_count` can never exceed `global_redemption_limit`.
