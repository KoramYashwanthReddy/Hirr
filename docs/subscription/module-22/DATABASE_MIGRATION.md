# HirrApp Module 22: Database Schema & Migration Specification

## 1. Schema Modifications Overview

Module 22 adds comprehensive snapshot, lineage, and document-integrity columns to `billing_invoices`, and introduces two dedicated tables: `billing_invoice_lines` and `billing_invoice_sequences`.

All changes have been incorporated idempotently in `src/main/resources/schema.sql` (Section 40 and Section 62).

---

## 2. Table: `billing_invoices` (Extended)

```sql
-- Section 62 Idempotent Column Additions
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS billing_event_type VARCHAR(64);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS business_event_id VARCHAR(128);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS period_start TIMESTAMP;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS period_end TIMESTAMP;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS payment_terms VARCHAR(100);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS customer_tax_id VARCHAR(100);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS customer_tax_status VARCHAR(50);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_name VARCHAR(150);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_legal_name VARCHAR(150);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_trade_name VARCHAR(150);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_jurisdiction VARCHAR(50);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_address VARCHAR(500);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_tax_id VARCHAR(100);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_email VARCHAR(150);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_phone VARCHAR(50);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS discount_amount DECIMAL(12,2) DEFAULT 0.00;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS taxable_subtotal DECIMAL(12,2) DEFAULT 0.00;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS additional_charges DECIMAL(12,2) DEFAULT 0.00;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS credits_applied DECIMAL(12,2) DEFAULT 0.00;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_paid DECIMAL(12,2) DEFAULT 0.00;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_refunded DECIMAL(12,2) DEFAULT 0.00;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_due DECIMAL(12,2) DEFAULT 0.00;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS snapshot_json TEXT;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_status VARCHAR(32) DEFAULT 'PENDING';
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_hash VARCHAR(128);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_generated_at TIMESTAMP;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_generation_error TEXT;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS void_reason VARCHAR(500);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS voided_at TIMESTAMP;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS voided_by VARCHAR(150);
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS correction_type VARCHAR(50) DEFAULT 'NONE';
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS corrected_invoice_id BIGINT;
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
```

---

## 3. Table: `billing_invoice_lines`

```sql
CREATE TABLE IF NOT EXISTS billing_invoice_lines (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    line_number INT NOT NULL,
    line_type VARCHAR(50) DEFAULT 'SUBSCRIPTION',
    product_code VARCHAR(100),
    product_id VARCHAR(100),
    product_name VARCHAR(200),
    plan_version_id BIGINT,
    description VARCHAR(500) NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    unit_price DECIMAL(12,2) NOT NULL,
    gross_amount DECIMAL(12,2) NOT NULL,
    discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    taxable_amount DECIMAL(12,2) NOT NULL,
    tax_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    line_total DECIMAL(12,2) NOT NULL,
    net_total DECIMAL(12,2),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    period_start TIMESTAMP,
    period_end TIMESTAMP,
    discount_explanation VARCHAR(255),
    discount_description VARCHAR(255),
    tax_description VARCHAR(255),
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_inv_line_invoice FOREIGN KEY (invoice_id) REFERENCES billing_invoices(id) ON DELETE CASCADE
);
```

---

## 4. Table: `billing_invoice_sequences`

```sql
CREATE TABLE IF NOT EXISTS billing_invoice_sequences (
    sequence_key VARCHAR(32) PRIMARY KEY,
    current_val BIGINT NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

---

## 5. Performance Indexes

```sql
CREATE INDEX IF NOT EXISTS idx_invoice_event ON billing_invoices (billing_event_type, business_event_id);
CREATE INDEX IF NOT EXISTS idx_invoice_idempotency ON billing_invoices (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_invoice_billing_acc ON billing_invoices (billing_account_id, created_at);
CREATE INDEX IF NOT EXISTS idx_inv_line_invoice ON billing_invoice_lines (invoice_id, line_number);
```
