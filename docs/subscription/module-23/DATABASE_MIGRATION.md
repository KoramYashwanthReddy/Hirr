# Module 23: Database Migration Specification

## 1. Migration Summary
- **Target Schema**: Section 63 of `src/main/resources/schema.sql`
- **Module ID**: Module 23 — Invoice PDF, Download & Document Delivery Engine
- **Engine**: H2 / MySQL 8.0+ compatible DDL
- **Safety**: Purely additive migration (`CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`). Preserves existing `billing_invoices` and `billing_invoice_lines` rows without data destruction.

---

## 2. Table Definitions

### 2.1 `billing_invoice_documents`
Tracks all physical and rendered document artifacts for an invoice.
```sql
CREATE TABLE IF NOT EXISTS billing_invoice_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    document_type VARCHAR(50) NOT NULL DEFAULT 'INVOICE_PDF',
    document_version INT NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING_GENERATION',
    storage_provider VARCHAR(50) NOT NULL DEFAULT 'LOCAL_FILESYSTEM',
    storage_reference VARCHAR(500),
    mime_type VARCHAR(100) NOT NULL DEFAULT 'application/pdf',
    file_size BIGINT,
    checksum_sha256 VARCHAR(64),
    template_version VARCHAR(50) DEFAULT 'v1.4',
    generated_at TIMESTAMP,
    generated_by VARCHAR(100),
    error_message VARCHAR(1000),
    error_category VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_inv_doc_version UNIQUE (invoice_id, document_version)
);
```

### 2.2 `billing_invoice_deliveries`
Tracks high-level invoice notification and document delivery requests.
```sql
CREATE TABLE IF NOT EXISTS billing_invoice_deliveries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    document_id BIGINT,
    recipient_email VARCHAR(150) NOT NULL,
    recipient_name VARCHAR(150),
    delivery_channel VARCHAR(50) NOT NULL DEFAULT 'EMAIL_LINK',
    delivery_status VARCHAR(50) NOT NULL DEFAULT 'QUEUED',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_attempt_at TIMESTAMP,
    last_attempt_at TIMESTAMP,
    sent_at TIMESTAMP,
    delivered_at TIMESTAMP,
    failure_reason VARCHAR(1000),
    failure_classification VARCHAR(100) DEFAULT 'NONE',
    provider_message_id VARCHAR(150),
    idempotency_key VARCHAR(150) NOT NULL UNIQUE,
    trigger_type VARCHAR(50) NOT NULL DEFAULT 'AUTOMATIC',
    triggered_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### 2.3 `billing_invoice_delivery_attempts`
Audits individual transmission attempts, provider latencies, and responses.
```sql
CREATE TABLE IF NOT EXISTS billing_invoice_delivery_attempts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    delivery_id BIGINT NOT NULL,
    attempt_number INT NOT NULL,
    status VARCHAR(50) NOT NULL,
    provider_message_id VARCHAR(150),
    error_message VARCHAR(1000),
    failure_classification VARCHAR(100) DEFAULT 'NONE',
    latency_ms BIGINT DEFAULT 0,
    attempted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

---

## 3. Operational Indexes

```sql
CREATE INDEX IF NOT EXISTS idx_inv_doc_invoice ON billing_invoice_documents(invoice_id);
CREATE INDEX IF NOT EXISTS idx_inv_doc_status ON billing_invoice_documents(status);
CREATE INDEX IF NOT EXISTS idx_inv_doc_checksum ON billing_invoice_documents(checksum_sha256);
CREATE INDEX IF NOT EXISTS idx_inv_deliv_invoice ON billing_invoice_deliveries(invoice_id);
CREATE INDEX IF NOT EXISTS idx_inv_deliv_status ON billing_invoice_deliveries(delivery_status, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_inv_deliv_idempotency ON billing_invoice_deliveries(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_inv_deliv_att_delivery ON billing_invoice_delivery_attempts(delivery_id);
```

---

## 4. Rollback Procedure
If rollback is required:
```sql
DROP TABLE IF EXISTS billing_invoice_delivery_attempts;
DROP TABLE IF EXISTS billing_invoice_deliveries;
DROP TABLE IF EXISTS billing_invoice_documents;
```
Existing `billing_invoices` records remain intact, retaining their financial snapshot data.
