# Module 36: Database Integrity & Constraints Specification

## 1. Schema Section 76 DDL Invariants

Section 76 was appended to `src/main/resources/schema.sql` with the project delimiter `^^^`:

### 1.1 Optimistic Locking Column
```sql
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0^^^
```
Guarantees that `SubscriptionEntity` participates in Hibernate/JPA optimistic locking across all updates.

### 1.2 Idempotent Check Constraints
Created inside an idempotent PostgreSQL `DO $$ BEGIN ... END $$;` block to ensure execution safety in both fresh environments and databases containing live records:

```sql
DO $$
BEGIN
    -- Subscriptions: Non-negative price
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_sub_price') THEN
        ALTER TABLE billing_subscriptions ADD CONSTRAINT chk_sub_price CHECK (current_price >= 0);
    END IF;

    -- Payment Transactions: Non-negative transaction amounts
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_tx_amount') THEN
        ALTER TABLE billing_payment_transactions ADD CONSTRAINT chk_tx_amount CHECK (amount >= 0);
    END IF;

    -- Invoices: Non-negative total and subtotal amounts
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_invoice_total') THEN
        ALTER TABLE billing_invoices ADD CONSTRAINT chk_invoice_total CHECK (total_amount >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_invoice_subtotal') THEN
        ALTER TABLE billing_invoices ADD CONSTRAINT chk_invoice_subtotal CHECK (subtotal >= 0);
    END IF;

    -- Refunds: Strictly positive refund values
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_refund_amount') THEN
        ALTER TABLE billing_refunds ADD CONSTRAINT chk_refund_amount CHECK (amount > 0);
    END IF;

    -- Subscription Periods: End date must not precede start date
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_sub_dates') THEN
        ALTER TABLE billing_subscriptions ADD CONSTRAINT chk_sub_dates 
            CHECK (current_period_end IS NULL OR current_period_start IS NULL OR current_period_end >= current_period_start);
    END IF;
END $$^^^
```

---

## 2. Lock Contention & Indexing Strategy

To minimize index scans and prevent table-level escalation during row-level locking, the following composite indexes were introduced:

```sql
-- Fast candidate retrieval for due renewals without full-table locks:
CREATE INDEX IF NOT EXISTS idx_sub_period_renew ON billing_subscriptions (status, current_period_end)^^^

-- High-velocity payment status lookup by provider:
CREATE INDEX IF NOT EXISTS idx_tx_provider_status ON billing_payment_transactions (provider, status, created_at DESC)^^^

-- Cumulative refund aggregation optimization:
CREATE INDEX IF NOT EXISTS idx_refund_tx_status ON billing_refunds (transaction_id, status)^^^
```
