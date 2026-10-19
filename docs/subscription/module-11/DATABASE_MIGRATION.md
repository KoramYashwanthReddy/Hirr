# Module 11 — Database Migrations and Schema Reconciliation

## 1. Schema Reconciliation Strategy

Module 11 reuses the existing `billing_payment_transactions` table to avoid duplicate payment records or fragmented audit histories.

The table has been extended with Section 45.8 in `schema.sql` to support:
1. Multi-tenant billing account associations (`billing_account_id`).
2. Associated subscription reference (`subscription_id`).
3. Idempotency replay protection (`idempotency_key`).
4. Normalized error categorization (`failure_code`).
5. Background health/reconciliation audit tracking (`last_status_check_at`).
6. Concurrency control via optimistic locking (`version`).

---

## 2. SQL DDL Changes (`schema.sql` Section 45.8)

```sql
-- ============================================================================
-- Section 45.8: Module 11 Payment Provider Integration & Adapter Architecture
-- ============================================================================

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS billing_account_id BIGINT;

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS subscription_id BIGINT;

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128);

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS failure_code VARCHAR(64);

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS last_status_check_at TIMESTAMP;

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

-- Indexes for performance and multi-tenant lookup
CREATE INDEX IF NOT EXISTS idx_billing_pay_tx_billing_account 
    ON billing_payment_transactions(billing_account_id);

CREATE INDEX IF NOT EXISTS idx_billing_pay_tx_idempotency 
    ON billing_payment_transactions(billing_account_id, idempotency_key);

CREATE INDEX IF NOT EXISTS idx_billing_pay_tx_provider_order 
    ON billing_payment_transactions(provider, provider_order_id);
```

---

## 3. Entity Mapping Reconciliation

### `com.hyrrapp.modules.billing.entity.PaymentTransactionEntity`
Mapped fields:
```java
@Column(name = "billing_account_id")
private Long billingAccountId;

@Column(name = "subscription_id")
private Long subscriptionId;

@Column(name = "idempotency_key", length = 128)
private String idempotencyKey;

@Column(name = "failure_code", length = 64)
private String failureCode;

@Column(name = "last_status_check_at")
private LocalDateTime lastStatusCheckAt;

@Version
@Column(name = "version")
private Long version = 0L;
```
