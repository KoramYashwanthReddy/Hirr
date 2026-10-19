# MODULE 25: DATABASE MIGRATION SPECIFICATION
## PostgreSQL Schema Definitions, Indexing & Constraints

---

### 1. Schema Section 65 Overview

Module 25 defines three core financial tables appended to `src/main/resources/schema.sql` (Section 65) using the standard HirrApp `^^^` batch delimiter:
1. `billing_financial_ledger_entries`: Immutable double-entry/directional financial journal.
2. `billing_account_credit_balances`: Materialized account credit balance projections with optimistic concurrency versioning.
3. `billing_financial_adjustments`: Controlled administrative adjustments with dual-control approval workflows.

---

### 2. DDL Definitions & Constraints

```sql
-- Table: billing_financial_ledger_entries
CREATE TABLE IF NOT EXISTS billing_financial_ledger_entries (
    id BIGSERIAL PRIMARY KEY,
    entry_reference VARCHAR(64) NOT NULL UNIQUE,
    posting_group_id VARCHAR(64),
    billing_account_id BIGINT NOT NULL,
    company_id BIGINT,
    user_id BIGINT,
    account_category VARCHAR(64) NOT NULL,
    entry_type VARCHAR(64) NOT NULL,
    direction VARCHAR(16) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    signed_amount NUMERIC(15, 2) NOT NULL,
    balance_after NUMERIC(15, 2) NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    source_transaction_type VARCHAR(64),
    source_transaction_id VARCHAR(128),
    business_reason VARCHAR(500),
    reversal_of_entry_id BIGINT,
    created_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_fle_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_fle_direction CHECK (direction IN ('DEBIT', 'CREDIT')),
    CONSTRAINT fk_fle_reversal FOREIGN KEY (reversal_of_entry_id) REFERENCES billing_financial_ledger_entries(id)
);

CREATE INDEX IF NOT EXISTS idx_fle_billing_account_created ON billing_financial_ledger_entries(billing_account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_fle_account_cat_curr ON billing_financial_ledger_entries(billing_account_id, currency, account_category);
CREATE INDEX IF NOT EXISTS idx_fle_source_tx ON billing_financial_ledger_entries(source_transaction_type, source_transaction_id);
CREATE INDEX IF NOT EXISTS idx_fle_posting_group ON billing_financial_ledger_entries(posting_group_id);

-- Table: billing_account_credit_balances
CREATE TABLE IF NOT EXISTS billing_account_credit_balances (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    available_balance NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    pending_balance NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    lifetime_granted NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    lifetime_consumed NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    lifetime_refunded NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    last_entry_reference VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_bacb_account_currency UNIQUE (billing_account_id, currency),
    CONSTRAINT chk_bacb_available_balance_non_negative CHECK (available_balance >= 0)
);

CREATE INDEX IF NOT EXISTS idx_bacb_account_currency ON billing_account_credit_balances(billing_account_id, currency);

-- Table: billing_financial_adjustments
CREATE TABLE IF NOT EXISTS billing_financial_adjustments (
    id BIGSERIAL PRIMARY KEY,
    adjustment_reference VARCHAR(64) NOT NULL UNIQUE,
    billing_account_id BIGINT NOT NULL,
    adjustment_type VARCHAR(64) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL',
    reason VARCHAR(500) NOT NULL,
    requested_by VARCHAR(128) NOT NULL,
    approved_by VARCHAR(128),
    approval_notes VARCHAR(500),
    ledger_entry_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    posted_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT chk_bfa_amount_positive CHECK (amount > 0),
    CONSTRAINT fk_bfa_ledger_entry FOREIGN KEY (ledger_entry_id) REFERENCES billing_financial_ledger_entries(id)
);

CREATE INDEX IF NOT EXISTS idx_bfa_account_status ON billing_financial_adjustments(billing_account_id, status);
CREATE INDEX IF NOT EXISTS idx_bfa_status ON billing_financial_adjustments(status);
```

---

### 3. Integrity Guarantees
- `amount > 0`: Both entries and adjustments strictly forbid negative or zero monetary entries.
- `available_balance >= 0`: CHECK constraint guarantees no accidental overdrafts.
- `UNIQUE (idempotency_key)`: Database-enforced posting deduplication protects against webhook retries, network glitches, or concurrent payment submissions.
- `version BIGINT NOT NULL DEFAULT 0`: Enables Hibernate `@Version` optimistic locking for concurrent balance mutation protection.
- `FOREIGN KEY (reversal_of_entry_id)`: Self-referential FK guarantees that reversals point to valid historical ledger rows.
