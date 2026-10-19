# Module 31: Database Migration & Schema Design

## 1. Schema Extensions (Section 71 in `schema.sql`)

### 1.1 `billing_organization_profiles`
Stores legal entity details, billing address, tax registration, and primary billing contact.
```sql
CREATE TABLE IF NOT EXISTS billing_organization_profiles (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    legal_company_name VARCHAR(200) NOT NULL,
    tax_id VARCHAR(50),
    tax_id_type VARCHAR(50) DEFAULT 'GSTIN',
    billing_contact_name VARCHAR(150) NOT NULL,
    billing_contact_email VARCHAR(150) NOT NULL,
    billing_contact_phone VARCHAR(30),
    billing_address_line1 VARCHAR(255) NOT NULL,
    billing_address_line2 VARCHAR(255),
    city VARCHAR(100) NOT NULL,
    state_or_province VARCHAR(100),
    postal_code VARCHAR(20) NOT NULL,
    country_code VARCHAR(10) NOT NULL DEFAULT 'IN',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    notes VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);
```

### 1.2 `billing_ownership_transfers`
Audit-ready record of ownership transfers between users within an organization.
```sql
CREATE TABLE IF NOT EXISTS billing_ownership_transfers (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    transfer_token VARCHAR(64) NOT NULL UNIQUE,
    current_owner_user_id BIGINT NOT NULL REFERENCES users(id),
    target_owner_user_id BIGINT NOT NULL REFERENCES users(id),
    target_owner_email VARCHAR(150) NOT NULL,
    reason VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);
```

### 1.3 `billing_tenant_diagnostics_logs`
Tracks detected multi-tenant inconsistencies and diagnostic remediation status.
```sql
CREATE TABLE IF NOT EXISTS billing_tenant_diagnostics_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    billing_account_id BIGINT,
    issue_category VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'WARNING',
    description VARCHAR(1000) NOT NULL,
    remediation_suggestion VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by VARCHAR(100)
);
```

## 2. Safe Backfill & Legacy Data Strategy

1. **Non-destructive Reconciliation**: `BillingAccountService.getOrCreateCompanyAccount(companyId, actorEmail)` ensures every existing company obtains or links to its unique company billing account without duplicating rows or fabricating financial data.
2. **Individual Subscriptions Preserved**: Individual user subscriptions retain `accountType = INDIVIDUAL` and `userId` ownership. They are never automatically co-mingled or converted into company accounts merely because an individual joins a company.
3. **Audited Remediation**: Inconsistencies detected during diagnostics are flagged for administrative verification rather than being silently reassigned.
