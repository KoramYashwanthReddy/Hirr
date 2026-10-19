# DATABASE MIGRATION SPECIFICATION

## Module 18 — Failed Payment, Dunning & Recovery Engine

---

## 1. Schema Section 58 Overview

Module 18 introduces durable storage for payment recovery cases and execution attempts directly in `src/main/resources/schema.sql`.

### Tables Created

1. **`billing_payment_recovery_cases`**:
   - `id`: BIGSERIAL PRIMARY KEY
   - `recovery_case_ref`: VARCHAR(100) NOT NULL UNIQUE
   - `subscription_id`: BIGINT NOT NULL REFERENCES subscriptions(id)
   - `billing_account_id`: BIGINT NOT NULL REFERENCES billing_accounts(id)
   - `customer_id`: BIGINT NOT NULL
   - `customer_type`: VARCHAR(20) NOT NULL
   - `invoice_id`: BIGINT
   - `renewal_occurrence_ref`: VARCHAR(100)
   - `last_payment_attempt_id`: BIGINT
   - `failure_category`: VARCHAR(50) NOT NULL
   - `status`: VARCHAR(30) NOT NULL
   - `attempt_count`: INT NOT NULL DEFAULT 0
   - `max_attempts`: INT NOT NULL DEFAULT 3
   - `first_failure_at`: TIMESTAMP NOT NULL
   - `last_attempt_at`: TIMESTAMP
   - `next_retry_at`: TIMESTAMP
   - `recovery_deadline`: TIMESTAMP
   - `grace_period_end_date`: TIMESTAMP
   - `customer_action_required`: BOOLEAN DEFAULT FALSE
   - `next_permitted_action`: VARCHAR(50) NOT NULL
   - `last_error_code`: VARCHAR(100)
   - `customer_safe_message`: VARCHAR(500)
   - `diagnostic_reason`: VARCHAR(1000)
   - `amount`: NUMERIC(15,2) NOT NULL
   - `currency`: VARCHAR(10) NOT NULL DEFAULT 'INR'
   - `provider`: VARCHAR(50) DEFAULT 'RAZORPAY'
   - `provider_payment_id`: VARCHAR(100)
   - `reconciled_by`: VARCHAR(100)
   - `reconciliation_notes`: VARCHAR(1000)
   - `locked_by`: VARCHAR(100)
   - `locked_until`: TIMESTAMP
   - `completed_at`: TIMESTAMP
   - `created_at`: TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
   - `updated_at`: TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
   - `version`: BIGINT NOT NULL DEFAULT 0

2. **`billing_payment_recovery_attempts`**:
   - `id`: BIGSERIAL PRIMARY KEY
   - `recovery_case_id`: BIGINT NOT NULL REFERENCES billing_payment_recovery_cases(id) ON DELETE CASCADE
   - `attempt_number`: INT NOT NULL
   - `idempotency_key`: VARCHAR(120) NOT NULL UNIQUE
   - `attempt_type`: VARCHAR(30) NOT NULL
   - `status`: VARCHAR(30) NOT NULL
   - `provider`: VARCHAR(50) DEFAULT 'RAZORPAY'
   - `provider_payment_id`: VARCHAR(100)
   - `failure_category`: VARCHAR(50)
   - `error_code`: VARCHAR(100)
   - `error_message`: VARCHAR(500)
   - `amount`: NUMERIC(15,2) NOT NULL
   - `currency`: VARCHAR(10) NOT NULL DEFAULT 'INR'
   - `actor`: VARCHAR(100) NOT NULL
   - `created_at`: TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP

---

## 2. Indexes & Performance Optimization

```sql
CREATE INDEX IF NOT EXISTS idx_recovery_cases_sub_id ON billing_payment_recovery_cases(subscription_id);
CREATE INDEX IF NOT EXISTS idx_recovery_cases_acc_id ON billing_payment_recovery_cases(billing_account_id);
CREATE INDEX IF NOT EXISTS idx_recovery_cases_due_retry ON billing_payment_recovery_cases(status, next_retry_at) 
    WHERE status IN ('RETRY_SCHEDULED', 'OPEN', 'GRACE_PERIOD');
CREATE INDEX IF NOT EXISTS idx_recovery_cases_locked ON billing_payment_recovery_cases(locked_until) 
    WHERE locked_until IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_recovery_cases_created ON billing_payment_recovery_cases(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_recovery_attempts_case_id ON billing_payment_recovery_attempts(recovery_case_id);
```
