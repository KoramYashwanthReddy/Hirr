# Module 13: Database Migration

## 1. Migration Overview

To maintain an immutable, durable cryptographic audit trail without mutating core financial ledger records, Module 13 adds verification audit columns to `billing_payment_transactions`.

The migration is appended to `src/main/resources/schema.sql` as Section 48, using idempotent `ADD COLUMN IF NOT EXISTS` syntax compatible with PostgreSQL and H2.

---

## 2. SQL DDL Statements

```sql
-- =========================================================================
-- SECTION 48: MODULE 13 - PAYMENT VERIFICATION AUDIT & INTEGRITY COLUMNS
-- =========================================================================

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS verification_outcome VARCHAR(50);

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS verification_method VARCHAR(50);

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS verification_discrepancy VARCHAR(255);

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS verified_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE billing_payment_transactions 
    ADD COLUMN IF NOT EXISTS verified_by VARCHAR(100);

-- Indexes for audit lookup and verification queries
CREATE INDEX IF NOT EXISTS idx_billing_pay_tx_outcome 
    ON billing_payment_transactions(verification_outcome);

CREATE INDEX IF NOT EXISTS idx_billing_pay_tx_verified_at 
    ON billing_payment_transactions(verified_at);
```

---

## 3. Entity Mapping

In `PaymentTransactionEntity.java`:

```java
@Enumerated(EnumType.STRING)
@Column(name = "verification_outcome", length = 50)
private PaymentVerificationOutcome verificationOutcome;

@Column(name = "verification_method", length = 50)
private String verificationMethod;

@Column(name = "verification_discrepancy", length = 255)
private String verificationDiscrepancy;

@Column(name = "verified_at")
private Instant verifiedAt;

@Column(name = "verified_by", length = 100)
private String verifiedBy;
```

Backward compatibility is preserved; existing records default to `null` and are safely handled by all services.
