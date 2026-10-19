# Module 34: Enterprise Contracts & Pricing Engine — Database Migration

## Schema Migration Details
Module 34 database tables are integrated into `src/main/resources/schema.sql` under **Section 74: Enterprise Contracts, Custom Plans & Contract Pricing Engine**.

In adherence to project standards, all statements terminate with the configured delimiter `^^^`.

### 1. `enterprise_contracts` Table
Captures primary contract headers and commercial agreements.

```sql
CREATE TABLE IF NOT EXISTS enterprise_contracts (
    id BIGSERIAL PRIMARY KEY,
    contract_number VARCHAR(100) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    billing_account_id BIGINT,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    contract_type VARCHAR(30) NOT NULL DEFAULT 'NEW',
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    start_date TIMESTAMP NOT NULL,
    end_date TIMESTAMP NOT NULL,
    renewal_date TIMESTAMP,
    renewal_policy VARCHAR(30) NOT NULL DEFAULT 'MANUAL_RENEW',
    payment_terms VARCHAR(30) NOT NULL DEFAULT 'DUE_ON_RECEIPT',
    billing_interval VARCHAR(30) NOT NULL DEFAULT 'ANNUAL',
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    custom_plan_name VARCHAR(150),
    committed_seats INT NOT NULL DEFAULT 1,
    additional_seat_price NUMERIC(12,2) DEFAULT 0.00,
    negotiated_price NUMERIC(12,2) NOT NULL,
    discount_type VARCHAR(30) NOT NULL DEFAULT 'NONE',
    discount_value NUMERIC(12,2) DEFAULT 0.00,
    minimum_financial_commitment NUMERIC(12,2),
    overage_terms_json TEXT,
    tax_config_json TEXT,
    contract_owner_email VARCHAR(150),
    sales_rep_email VARCHAR(150),
    finance_reviewer_email VARCHAR(150),
    internal_notes TEXT,
    current_version_number INT NOT NULL DEFAULT 1,
    active_version_id BIGINT,
    approved_by_user_id BIGINT,
    approved_by_email VARCHAR(150),
    approved_at TIMESTAMP,
    activated_at TIMESTAMP,
    suspended_at TIMESTAMP,
    terminated_at TIMESTAMP,
    termination_reason VARCHAR(500),
    created_by_user_id BIGINT,
    created_by_email VARCHAR(150),
    updated_by_email VARCHAR(150),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^
```

### 2. `enterprise_contract_versions` Table
Maintains immutable snapshots of each approved version and amendment.

```sql
CREATE TABLE IF NOT EXISTS enterprise_contract_versions (
    id BIGSERIAL PRIMARY KEY,
    contract_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    custom_plan_name VARCHAR(150),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    billing_interval VARCHAR(30) NOT NULL DEFAULT 'ANNUAL',
    negotiated_price NUMERIC(12,2) NOT NULL,
    committed_seats INT NOT NULL DEFAULT 1,
    additional_seat_price NUMERIC(12,2) DEFAULT 0.00,
    discount_type VARCHAR(30) NOT NULL DEFAULT 'NONE',
    discount_value NUMERIC(12,2) DEFAULT 0.00,
    effective_start_date TIMESTAMP NOT NULL,
    effective_end_date TIMESTAMP NOT NULL,
    change_reason VARCHAR(500),
    previous_version_id BIGINT,
    approved_by_user_id BIGINT,
    approved_by_email VARCHAR(150),
    approved_at TIMESTAMP,
    created_by_user_id BIGINT,
    created_by_email VARCHAR(150),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_contract_version UNIQUE (contract_id, version_number)
)^^^
```

### 3. Supporting Tables
- `enterprise_contract_approval_records`: Records review recommendations, approval signoffs, and change requests.
- `enterprise_contract_history`: Immutable audit trail of lifecycle state transitions with actor attribution.
- `enterprise_contract_documents`: Secure legal agreement references with cryptographic metadata and file URLs.
